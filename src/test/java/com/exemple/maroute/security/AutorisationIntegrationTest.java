package com.exemple.maroute.security;

import com.exemple.maroute.MarouteIntegrationTest;
import com.exemple.maroute.dto.ReservationRequestDTO;
import com.exemple.maroute.dto.ReservationResponseDTO;
import com.exemple.maroute.dto.TrajetResponseDTO;
import com.exemple.maroute.dto.VehiculeResponseDTO;
import com.exemple.maroute.entity.Conducteur;
import com.exemple.maroute.entity.Passager;
import com.exemple.maroute.entity.Utilisateur;
import com.exemple.maroute.enums.Role;
import com.exemple.maroute.paiement.dto.PaiementResponseDTO;
import com.exemple.maroute.repository.ConducteurRepository;
import com.exemple.maroute.repository.PassagerRepository;
import com.exemple.maroute.repository.UtilisateurRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@MarouteIntegrationTest
@Transactional
class AutorisationIntegrationTest {

    private static final String VEHICULE = """
            {"marque":"Dacia","modele":"Logan","immatriculation":"123-A","couleur":"bleu","capacite":4}
            """;
    private static final String PROFIL = """
            {"nom":"Amrani","prenom":"Salma","email":"salma@maroute.ma","telephone":"0600000000"}
            """;

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JwtService jwt;
    @Autowired UtilisateurRepository utilisateurs;
    @Autowired ConducteurRepository conducteurs;
    @Autowired PassagerRepository passagers;

    private Long conducteurId;
    private Long passagerId;
    private String conducteur;
    private String autreConducteur;
    private String passager;
    private String autrePassager;

    @BeforeEach
    void setUp() {
        Conducteur hamid = conducteurs.save(new Conducteur("Alaoui", "Hamid", "hamid@maroute.ma", "06", "P1"));
        Conducteur ali = conducteurs.save(new Conducteur("Alaoui", "Ali", "ali@maroute.ma", "07", "P2"));
        Passager salma = passagers.save(new Passager("Amrani", "Salma", "salma@maroute.ma", "08"));
        Passager sana = passagers.save(new Passager("Amrani", "Sana", "sana@maroute.ma", "09"));
        conducteurId = hamid.getId();
        passagerId = salma.getId();
        autreConducteur = token(new Utilisateur(ali.getEmail(), "hash", Role.CONDUCTEUR, ali, null));
        conducteur = token(new Utilisateur(hamid.getEmail(), "hash", Role.CONDUCTEUR, hamid, null));
        autrePassager = token(new Utilisateur(sana.getEmail(), "hash", Role.PASSAGER, null, sana));
        passager = token(new Utilisateur(salma.getEmail(), "hash", Role.PASSAGER, null, salma));
    }

    @Test
    void lesListesEtRecherchesSontPartageesMaisLesProfilsSontPrives() throws Exception {
        for (String acteur : new String[]{conducteur, passager}) {
            appel(acteur, get("/api/conducteurs")).andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].nom").exists()).andExpect(jsonPath("$[0].numeroPermis").doesNotExist());
            appel(acteur, get("/api/passagers/recherche?email=salma@maroute.ma"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.telephone").doesNotExist());
            appel(acteur, get("/api/conducteurs/recherche/nom?nom=Ali")).andExpect(status().isOk());
        }
        String profil = "/api/passagers/" + passagerId;
        appel(passager, get(profil)).andExpect(status().isOk()).andExpect(jsonPath("$.telephone").value("08"));
        appel(passager, put(profil).content(PROFIL)).andExpect(status().isOk());
        interdit(autrePassager, get(profil));
        interdit(autrePassager, put(profil).content(PROFIL));
        interdit(conducteur, get(profil));
        appel(conducteur, get("/api/conducteurs/" + conducteurId)).andExpect(status().isOk());
        interdit(autreConducteur, get("/api/conducteurs/" + conducteurId));
        interdit(passager, get("/api/conducteurs/" + conducteurId));
    }

    @Test
    void unCompteNeCreeQueSonPropreProfilUneFois() throws Exception {
        String nouveau = token(new Utilisateur("nouveau@maroute.ma", "hash", Role.PASSAGER, null, null));
        String body = PROFIL.replace("salma@", "nouveau@");
        appel(nouveau, post("/api/passagers").content(body)).andExpect(status().isCreated());
        interdit(nouveau, post("/api/passagers").content(body));
        interdit(conducteur, post("/api/passagers").content(body));
    }

    @Test
    void seulLeConducteurProprietaireGereSonVehicule() throws Exception {
        VehiculeResponseDTO voiture = ajouterVehicule();
        String uri = "/api/vehicules/" + voiture.id();
        String liste = "/api/conducteurs/" + conducteurId + "/vehicules";
        appel(conducteur, get(uri)).andExpect(status().isOk());
        appel(conducteur, put(uri).content(VEHICULE)).andExpect(status().isOk());
        appel(conducteur, get(liste)).andExpect(status().isOk());
        interdit(passager, get(uri));
        interdit(passager, post("/api/vehicules").content(VEHICULE));
        interdit(autreConducteur, get(liste));
        interdit(autreConducteur, get(uri));
        interdit(autreConducteur, put(uri).content(VEHICULE));
        interdit(autreConducteur, post("/api/vehicules")
                .content(VEHICULE.replace("{", "{\"conducteurId\":" + conducteurId + ",")));
    }

    @Test
    void seulLeProprietairePiloteLeTrajetEtLePassagerPeutLeRechercher() throws Exception {
        TrajetResponseDTO trajet = publier();
        String uri = "/api/trajets/" + trajet.id();
        String recherche = "/api/trajets/recherche?villeDepart=Rabat&villeArrivee=Fes&date="
                + trajet.dateDepart().toLocalDate();
        appel(conducteur, get(uri)).andExpect(status().isOk()).andExpect(jsonPath("$.vehicule").exists());
        appel(passager, get(uri)).andExpect(status().isOk())
                .andExpect(jsonPath("$.vehicule").doesNotExist())
                .andExpect(jsonPath("$.conducteur.numeroPermis").doesNotExist());
        appel(passager, get(recherche)).andExpect(status().isOk());
        interdit(conducteur, get(recherche));
        interdit(autreConducteur, get(uri));
        interdit(autreConducteur, patch(uri + "/terminer"));
        interdit(autreConducteur, patch(uri + "/annuler?conducteurId=" + conducteurId));
        interdit(passager, patch(uri + "/annuler"));
        interdit(passager, post("/api/trajets"));
        appel(conducteur, patch(uri + "/annuler")).andExpect(status().isNoContent());
    }

    @Test
    void seulesLesReservationsDuPassagerOuDuTrajetDuConducteurSontVisibles() throws Exception {
        TrajetResponseDTO trajet = publier();
        String body = """
                {"trajetId":%d,"pointMonteeId":%d,"pointDescenteId":%d,"nombrePlaces":1}
                """.formatted(trajet.id(), trajet.pointsArret().get(0).id(), trajet.pointsArret().get(1).id());
        ReservationResponseDTO reservation = creation(passager, "/api/reservations", body, ReservationResponseDTO.class);
        String historique = "/api/passagers/" + passagerId + "/reservations";
        String reservations = "/api/trajets/" + trajet.id() + "/reservations";
        String annuler = "/api/reservations/" + reservation.id() + "/annuler";
        appel(passager, get(historique)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].passagerId").value(passagerId));
        appel(conducteur, get(reservations)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(reservation.id()));
        interdit(conducteur, post("/api/reservations").content(body));
        interdit(autrePassager, post("/api/reservations")
                .content(body.replace("{", "{\"passagerId\":" + passagerId + ",")));
        interdit(autrePassager, get(historique));
        interdit(passager, get(reservations));
        interdit(autreConducteur, get(reservations));
        interdit(autrePassager, patch(annuler));
        interdit(autrePassager, patch(annuler + "?passagerId=" + passagerId));
        appel(passager, patch(annuler)).andExpect(status().isNoContent());
    }

    @Test
    void seulLePassagerProprietairePeutPayerConsulterEtSeFaireRembourser() throws Exception {
        var karim = passagers.save(new Passager("Idrissi", "Karim", "karim@maroute.ma", "05"));
        String acheteur = token(new Utilisateur(karim.getEmail(), "hash", Role.PASSAGER, null, karim));
        LocalDateTime depart = LocalDateTime.now().plusDays(4).withNano(0);
        String parcours = """
                {"vehiculeId":%d,"placesProposees":3,"pointsArret":[
                    {"ville":"Casablanca","heurePassage":"%s","prixDepuisDepart":0},
                    {"ville":"Marrakech","heurePassage":"%s","prixDepuisDepart":80}]}
                """.formatted(ajouterVehicule().id(), depart, depart.plusHours(3));
        var trajet = creation(conducteur, "/api/trajets", parcours, TrajetResponseDTO.class);
        Long monteeId = trajet.pointsArret().get(0).id();
        Long descenteId = trajet.pointsArret().get(1).id();
        var demande = new ReservationRequestDTO(null, trajet.id(), monteeId, descenteId, 2);
        var reservation = creation(acheteur, "/api/reservations", json.writeValueAsString(demande),
                ReservationResponseDTO.class);
        String corps = """
                {"reservationId":%d,"mode":"ESPECES"}
                """.formatted(reservation.id());
        interdit(autrePassager, post("/api/paiements").content(corps));
        var paiement = creation(acheteur, "/api/paiements", corps, PaiementResponseDTO.class);

        var autreDemande = new ReservationRequestDTO(null, trajet.id(), monteeId, descenteId, 1);
        var autreReservation = creation(autrePassager, "/api/reservations", json.writeValueAsString(autreDemande),
                ReservationResponseDTO.class);
        var autrePaiement = creation(autrePassager, "/api/paiements",
                """
                {"reservationId":%d,"mode":"ESPECES"}
                """.formatted(autreReservation.id()), PaiementResponseDTO.class);
        String uri = "/api/paiements/" + paiement.id();
        String remboursement = uri + "/remboursement";

        appel(acheteur, get(uri)).andExpect(status().isOk())
                .andExpect(jsonPath("$.montant").value(160.00))
                .andExpect(jsonPath("$.statut").value("PAYE"));
        appel(acheteur, get("/api/paiements/mes-paiements")).andExpect(status().isOk())
                .andExpect(jsonPath("$.contenu[0].id").value(paiement.id()))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.taille").value(10));
        appel(autrePassager, get("/api/paiements/mes-paiements")).andExpect(status().isOk())
                .andExpect(jsonPath("$.contenu[0].id").value(autrePaiement.id()))
                .andExpect(jsonPath("$.totalElements").value(1));
        interdit(autrePassager, get(uri));
        appel(acheteur, post(remboursement)).andExpect(status().isConflict());
        appel(acheteur, patch("/api/reservations/" + reservation.id() + "/annuler"))
                .andExpect(status().isNoContent());
        interdit(autrePassager, post(remboursement));
        appel(acheteur, post(remboursement)).andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("REMBOURSE"))
                .andExpect(jsonPath("$.montant").value(160.00));
        appel(acheteur, post(remboursement)).andExpect(status().isConflict());
        appel(autrePassager, get("/api/paiements/" + autrePaiement.id())).andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("PAYE"));
    }

    private String token(Utilisateur user) {
        return jwt.generateToken(new AuthenticatedUser(utilisateurs.save(user)));
    }

    private VehiculeResponseDTO ajouterVehicule() throws Exception {
        return creation(conducteur, "/api/vehicules", VEHICULE, VehiculeResponseDTO.class);
    }

    private TrajetResponseDTO publier() throws Exception {
        LocalDateTime depart = LocalDateTime.now().plusDays(4).withNano(0);
        String body = """
                {"vehiculeId":%d,"placesProposees":3,"pointsArret":[
                    {"ville":"Rabat","heurePassage":"%s","prixDepuisDepart":0},
                    {"ville":"Fes","heurePassage":"%s","prixDepuisDepart":60}]}
                """.formatted(ajouterVehicule().id(), depart, depart.plusHours(2));
        return creation(conducteur, "/api/trajets", body, TrajetResponseDTO.class);
    }

    private <T> T creation(String token, String uri, String body, Class<T> type) throws Exception {
        byte[] result = appel(token, post(uri).content(body)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsByteArray();
        return json.readValue(result, type);
    }

    private ResultActions appel(String token, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header("Authorization", "Bearer " + token).contentType(APPLICATION_JSON));
    }

    private void interdit(String token, MockHttpServletRequestBuilder request) throws Exception {
        appel(token, request).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.timestamp").exists()).andExpect(jsonPath("$.code").value(403))
                .andExpect(jsonPath("$.type").value("FORBIDDEN")).andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.chemin").exists());
    }
}
