package com.exemple.maroute.paiement.controller;

import com.exemple.maroute.entity.Passager;
import com.exemple.maroute.entity.Utilisateur;
import com.exemple.maroute.enums.Role;
import com.exemple.maroute.exception.BusinessException;
import com.exemple.maroute.exception.ForbiddenException;
import com.exemple.maroute.exception.ResourceNotFoundException;
import com.exemple.maroute.paiement.dto.PaiementRequestDTO;
import com.exemple.maroute.paiement.dto.PaiementResponseDTO;
import com.exemple.maroute.paiement.entity.ModePaiement;
import com.exemple.maroute.paiement.entity.StatutPaiement;
import com.exemple.maroute.paiement.service.PaiementService;
import com.exemple.maroute.security.AuthenticatedUser;
import com.exemple.maroute.security.CustomUserDetailsService;
import com.exemple.maroute.security.JwtProperties;
import com.exemple.maroute.security.JwtService;
import com.exemple.maroute.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PaiementController.class)
@Import({SecurityConfig.class, JwtService.class})
@EnableConfigurationProperties(JwtProperties.class)
@ActiveProfiles("test")
class PaiementControllerTest {

    private static final String URL = "/api/paiements";
    private static final String CORPS = """
            {"reservationId":12,"mode":"CARTE"}
            """;
    private static final PaiementRequestDTO DEMANDE = new PaiementRequestDTO(12L, ModePaiement.CARTE, null);
    private static final Long PASSAGER_ID = 7L;
    private static final Long PAIEMENT_ID = 42L;

    @Autowired MockMvc mvc;
    @Autowired JwtService jwt;
    @MockitoBean PaiementService paiements;
    @MockitoBean CustomUserDetailsService utilisateurs;

    @Test
    void payerRetourne201EtLeMontantDeLaReservation() throws Exception {
        when(paiements.payer(DEMANDE, PASSAGER_ID)).thenReturn(paiement(StatutPaiement.PAYE));

        appel(post(URL).content(CORPS))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.reservationId").value(12))
                .andExpect(jsonPath("$.passagerId").value(7))
                .andExpect(jsonPath("$.montant").value(50.00))
                .andExpect(jsonPath("$.statut").value("PAYE"))
                .andExpect(jsonPath("$.numeroCarte").doesNotExist());
    }

    @Test
    void consulterRetourneLePaiementDuPassager() throws Exception {
        when(paiements.consulterPaiement(PAIEMENT_ID, PASSAGER_ID)).thenReturn(paiement(StatutPaiement.PAYE));
        appel(get(URL + "/42")).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.statut").value("PAYE"));
    }

    @Test
    void mesPaiementsUtiliseLaPaginationEtLeProfilDuJwt() throws Exception {
        var page = PageRequest.of(1, 2);
        when(paiements.consulterMesPaiements(PASSAGER_ID, page))
                .thenReturn(new PageImpl<>(List.of(paiement(StatutPaiement.PAYE)), page, 3));

        appel(get(URL + "/mes-paiements?page=1&size=2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenu[0].passagerId").value(7))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.taille").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void rembourserRetourne200EtLaDateDuRemboursement() throws Exception {
        when(paiements.rembourser(PAIEMENT_ID, PASSAGER_ID)).thenReturn(paiement(StatutPaiement.REMBOURSE));
        appel(post(URL + "/42/remboursement")).andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("REMBOURSE"))
                .andExpect(jsonPath("$.dateRemboursement").isNotEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"mode\":\"CARTE\"}",
            "{\"reservationId\":0,\"mode\":\"CARTE\"}",
            "{\"reservationId\":12}",
            "{\"reservationId\":12,\"mode\":\"CHEQUE\"}",
            "{\"reservationId\":12,\"mode\":\"CARTE\",\"numeroCarte\":\"abc\"}",
            "{\"reservationId\":12,\"mode\":\"ESPECES\",\"montant\":1}",
            "{\"reservationId\":12,\"mode\":\"ESPECES\",\"passagerId\":9}"
    })
    void refuserUneDemandeInvalide(String corps) throws Exception {
        erreur(appel(post(URL).content(corps)), 400, URL);
        verifyNoInteractions(paiements);
    }

    @ParameterizedTest
    @ValueSource(strings = {"page=-1", "size=0", "size=51", "page=2147483647", "page=abc"})
    void refuserUnePaginationInvalide(String parametre) throws Exception {
        erreur(appel(get(URL + "/mes-paiements?" + parametre)), 400, URL + "/mes-paiements");
        verifyNoInteractions(paiements);
    }

    @Test
    void refuserSansJwt() throws Exception {
        erreur(mvc.perform(post(URL).contentType(APPLICATION_JSON).content(CORPS)), 401, URL);
        verifyNoInteractions(paiements);
    }

    @Test
    void refuserLesQuatreRoutesAuConducteur() throws Exception {
        String conducteur = bearer(Role.CONDUCTEUR, null);
        for (var requete : List.of(post(URL).content(CORPS), get(URL + "/42"),
                get(URL + "/mes-paiements"), post(URL + "/42/remboursement"))) {
            mvc.perform(requete.header("Authorization", conducteur).contentType(APPLICATION_JSON))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(403));
        }
        verifyNoInteractions(paiements);
    }

    @Test
    void refuserUnCompteSansProfilPassager() throws Exception {
        erreur(mvc.perform(get(URL + "/mes-paiements")
                .header("Authorization", bearer(Role.PASSAGER, null))), 403, URL + "/mes-paiements");
        verifyNoInteractions(paiements);
    }

    @Test
    void refuserLesRessourcesDUnAutrePassager() throws Exception {
        when(paiements.payer(DEMANDE, PASSAGER_ID)).thenThrow(new ForbiddenException("Réservation privée"));
        when(paiements.consulterPaiement(PAIEMENT_ID, PASSAGER_ID)).thenThrow(new ForbiddenException("Paiement privé"));
        when(paiements.rembourser(PAIEMENT_ID, PASSAGER_ID)).thenThrow(new ForbiddenException("Paiement privé"));

        erreur(appel(post(URL).content(CORPS)), 403, URL);
        erreur(appel(get(URL + "/42")), 403, URL + "/42");
        erreur(appel(post(URL + "/42/remboursement")), 403, URL + "/42/remboursement");
    }

    @Test
    void signalerUneReservationInexistante() throws Exception {
        when(paiements.payer(DEMANDE, PASSAGER_ID)).thenThrow(new ResourceNotFoundException("Réservation introuvable"));
        erreur(appel(post(URL).content(CORPS)), 404, URL);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Réservation déjà payée", "Réservation annulée"})
    void signalerUnConflitDePaiement(String motif) throws Exception {
        when(paiements.payer(DEMANDE, PASSAGER_ID)).thenThrow(new BusinessException(motif));
        erreur(appel(post(URL).content(CORPS)), 409, URL);
    }

    @Test
    void refuserLeRemboursementAvantAnnulation() throws Exception {
        when(paiements.rembourser(PAIEMENT_ID, PASSAGER_ID)).thenThrow(new BusinessException("Réservation confirmée"));
        erreur(appel(post(URL + "/42/remboursement")), 409, URL + "/42/remboursement");
    }

    private ResultActions appel(MockHttpServletRequestBuilder requete) throws Exception {
        Passager profil = mock(Passager.class);
        when(profil.getId()).thenReturn(PASSAGER_ID);
        return mvc.perform(requete.contentType(APPLICATION_JSON)
                .header("Authorization", bearer(Role.PASSAGER, profil)));
    }

    private String bearer(Role role, Passager profil) {
        Utilisateur compte = mock(Utilisateur.class);
        when(compte.getId()).thenReturn(101L);
        when(compte.getEmail()).thenReturn("test@maroute.ma");
        when(compte.getRole()).thenReturn(role);
        when(compte.isActif()).thenReturn(true);
        when(compte.getPassager()).thenReturn(profil);
        AuthenticatedUser principal = new AuthenticatedUser(compte);
        when(utilisateurs.loadById(101L)).thenReturn(principal);
        return "Bearer " + jwt.generateToken(principal);
    }

    private PaiementResponseDTO paiement(StatutPaiement statut) {
        var date = LocalDateTime.of(2026, 12, 15, 10, 0);
        return new PaiementResponseDTO(PAIEMENT_ID, 12L, PASSAGER_ID, new BigDecimal("50.00"),
                ModePaiement.CARTE, statut, null, date, statut == StatutPaiement.REMBOURSE ? date.plusHours(1) : null);
    }

    private void erreur(ResultActions resultat, int code, String chemin) throws Exception {
        resultat.andExpect(status().is(code))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.chemin").value(chemin));
    }
}
