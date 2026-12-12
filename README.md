Maroute

Maroute est une API REST de covoiturage multi-étapes. Un conducteur publie un trajet avec plusieurs arrêts, par exemple Rabat, Casablanca, Settat puis Marrakech, et chaque passager réserve seulement la portion qui l'intéresse, au prix de cette portion.

La [documentation JWT](docs/securite-jwt.md) détaille la création des comptes de test, le schéma de connexion et de renouvellement, les droits par rôle et les réponses 401 et 403.

J'ai réalisé ce projet seul, pendant la formation Simplon, en Java et Spring Boot. Le sujet m'a plu parce qu'il ne se limite pas à du CRUD : le prix, les places disponibles et les statuts d'un trajet dépendent les uns des autres, et il fallait que tout reste cohérent même quand plusieurs personnes réservent en même temps.

L'idée en un exemple

Hamid conduit de Rabat à Marrakech avec 3 places. Il indique le prix cumulé depuis le départ à chaque arrêt : Rabat 0 DH, Casablanca 40 DH, Settat 70 DH, Marrakech 120 DH.

Salma monte à Settat et descend à Marrakech, pour 1 place. Elle paie 120 − 70 = 50 DH. Il reste 2 places.
Karim monte à Casablanca et descend à Marrakech, pour 2 places. Il paie (120 − 40) × 2 = 160 DH. Le trajet passe automatiquement à COMPLET.
Imane essaie ensuite de réserver : elle reçoit une erreur 409 claire, car il n'y a plus de place.
Si Karim annule plus de 24 h avant le départ, les places se libèrent et le trajet redevient PUBLIE.
Ce que l'API permet
Créer et modifier des conducteurs, des véhicules et des passagers.
Publier un trajet avec ses arrêts, ses horaires et ses prix.
Rechercher des trajets par villes, date, nombre de places et prix maximum, avec pagination.
Réserver un segment, annuler une réservation, consulter l'historique d'un passager.
Terminer ou annuler un trajet (seul le conducteur propriétaire peut le faire). Annuler un trajet annule aussi toutes ses réservations confirmées.
Comment c'est construit

Le code suit une architecture en couches classique : le controller reçoit la requête et valide les données, le service applique les règles métier dans une transaction, le repository parle à PostgreSQL via Spring Data JPA.

```text
Client / Swagger
      |
      v
 Spring Security -> vérifie le JWT, le compte et le rôle
      |
      v
 Controller   -> reçoit la requête, valide le DTO (@Valid)
      |
      v
  Service     -> règles métier, @Transactional
      |
      v
 Repository   -> Spring Data JPA / JPQL
      |
      v
 PostgreSQL   -> lancé avec Docker Compose
```

Quelques principes que j'ai appliqués partout :

Les entités ne sortent jamais de l'API. Les échanges passent par des DTO (des record Java), convertis avec MapStruct.
Les services sont des interfaces avec une implémentation, ce qui rend les tests unitaires simples.
La validation se fait à un seul endroit, dans les DTO. Les entités gardent seulement les contraintes de base de données.
Le gestionnaire global renvoie les erreurs de sécurité en JSON. Les autres erreurs conservent aussi les champs de ProblemDetail.

Le modèle métier comporte six entités, Conducteur, Vehicule, Passager, Trajet, PointArret et Reservation. Utilisateur relie le compte au profil et RefreshToken conserve les empreintes des jetons de renouvellement. Un trajet est composé de ses points d'arrêt, qui n'existent pas sans lui. Une réservation référence un passager, un trajet, un point de montée et un point de descente.

Relations entre les entités :

un conducteur possède plusieurs véhicules ;
un véhicule sert à plusieurs trajets ;
un trajet se compose de points d'arrêt (au moins deux) ;
un passager effectue plusieurs réservations ;
une réservation porte sur un trajet, avec un point de montée et un point de descente.
Les choix techniques dont je suis le plus satisfait

Éviter la sur-réservation. Si deux passagers réservent la dernière place au même moment, un seul doit réussir. Le service verrouille la ligne du trajet (findByIdForUpdate, verrou pessimiste) pendant la réservation, puis recalcule les places restantes.

Ne pas stocker ce qui se calcule. Les places restantes ne sont pas une colonne : elles valent les places proposées moins les places des réservations confirmées. Il ne peut donc jamais y avoir de décalage entre un compteur et la réalité.

Une recherche efficace. La recherche est une seule requête JPQL paginée, qui renvoie directement un DTO (select new ...). Les places réservées sont calculées par une sous-requête, et le countQuery est écrit explicitement pour que la pagination reste correcte. Le détail d'un trajet utilise un JOIN FETCH pour éviter le problème des requêtes en cascade (N+1).

Des montants fiables. Tous les prix sont en BigDecimal avec deux décimales, jamais en double.

Des règles vérifiées. À la publication, un parcours doit commencer dans le futur avec un prix de 0, avoir des heures et des prix strictement croissants, et ne pas répéter une ville. Les emails sont normalisés (espaces retirés, minuscules) pour que l'unicité soit fiable.

Technologies

Java 17, Spring Boot (Web, Data JPA, Validation), PostgreSQL 16 lancé avec Docker Compose, MapStruct, SLF4J pour les logs, JUnit 5, Mockito et AssertJ pour les tests, Swagger pour documenter l'API, Maven.

Lancer le projet

Il faut Java 17 ou plus et Docker. En PowerShell, générer une clé de développement pour le terminal courant, puis démarrer PostgreSQL et l'API.

```powershell
$bytes = New-Object byte[] 32
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
$env:JWT_SECRET = [Convert]::ToBase64String($bytes)
docker compose up -d
.\mvnw.cmd spring-boot:run
```

L'API écoute sur http://localhost:8081 et [Swagger UI](http://localhost:8081/swagger-ui/index.html) permet de saisir le JWT dans **Authorize**. Docker Compose crée la base maroute. Suivre le [guide de première connexion](docs/securite-jwt.md#première-connexion) pour ajouter les comptes locaux.

Pour tester le scénario de l'exemple ci-dessus : créer un conducteur, lui ajouter un véhicule, créer des passagers, publier le trajet, puis enchaîner les réservations. Voici le corps de la publication :

```json
{
  "vehiculeId": 1,
  "placesProposees": 3,
  "pointsArret": [
    { "ville": "Rabat",      "heurePassage": "2030-12-10T17:00:00", "prixDepuisDepart": 0 },
    { "ville": "Casablanca", "heurePassage": "2030-12-10T18:15:00", "prixDepuisDepart": 40 },
    { "ville": "Settat",     "heurePassage": "2030-12-10T19:15:00", "prixDepuisDepart": 70 },
    { "ville": "Marrakech",  "heurePassage": "2030-12-10T21:30:00", "prixDepuisDepart": 120 }
  ]
}
```

Une réservation refusée renvoie par exemple :

```json
{
  "title": "Règle métier violée",
  "status": 409,
  "code": 409,
  "type": "about:blank",
  "message": "le trajet est complet",
  "chemin": "/api/reservations",
  "detail": "le trajet est complet",
  "timestamp": "2026-12-10T10:00:00",
  "path": "/api/reservations"
}
```

Les principaux endpoints sont regroupés par ressource dans Swagger : /api/conducteurs, /api/vehicules, /api/passagers, /api/trajets (dont /recherche, /terminer et /annuler) et /api/reservations.

Tests
```bash
./mvnw test
```

Les services sont couverts par des tests unitaires (JUnit 5, Mockito, AssertJ). Je teste les cas normaux, mais surtout les refus : trajet complet, annulation après le délai de 24 h, conducteur qui n'est pas propriétaire, parcours invalide, email ou immatriculation déjà utilisés, ressource introuvable.

Les tests d'intégration de sécurité utilisent MockMvc et H2 en mode PostgreSQL avec le profil `test`. Ils couvrent notamment la rotation concurrente, la désactivation de compte et les refus d'accès aux ressources d'un autre propriétaire.

Ce que j'ai appris

Structurer une API en couches propres, modéliser un trajet à plusieurs étapes avec JPA, et surtout garantir la cohérence des données : transactions, verrou, erreurs explicites. J'ai aussi appris à écrire des tests qui vérifient les règles métier plutôt que de simplement faire monter un pourcentage.

Limites et suite

Je voudrais aussi ajouter des tests d'intégration sur un vrai PostgreSQL avec Testcontainers, dont un test de réservations simultanées, des migrations Flyway à la place de ddl-auto: update, et une recherche avec correspondance entre deux trajets.

Auteur

Mariam Elhaimer, développeuse Java . [LinkedIn](https://www.linkedin.com/in/mariam-elhaimer/) 
