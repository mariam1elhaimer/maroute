# Authentification JWT et autorisation dans Maroute

Chaque appel métier présente un access token dans `Authorization: Bearer <accessToken>`. Les trois routes `POST /api/auth/...` et la lecture de Swagger sont accessibles sans access token. Utiliser HTTPS en dehors du développement local.

## Première connexion

1. Définir `JWT_SECRET` et démarrer l'API comme indiqué dans le [README](../README.md). Utiliser une clé aléatoire privée d'au moins 32 caractères, stable entre les redémarrages et commune aux instances de l'API. Changer la clé invalide les JWT existants.
2. Attendre le démarrage de Spring. Hibernate crée les tables `utilisateur` et `refresh_token` si nécessaire. La colonne `utilisateur.actif` vaut `true` par défaut.
3. Sur une base de développement vide, ouvrir `docker compose exec db psql -U postgres -d maroute` dans un autre terminal. Exécuter le bloc suivant une fois. Il affiche les mots de passe aléatoires des comptes créés. Seules les empreintes BCrypt sont enregistrées. Les comptes existants restent inchangés.

```sql
CREATE EXTENSION IF NOT EXISTS pgcrypto;
WITH comptes(email, role, mdp) AS (
    SELECT email, role, encode(gen_random_bytes(18), 'hex')
    FROM (VALUES ('hamid@maroute.ma', 'CONDUCTEUR'),
                 ('salma@maroute.ma', 'PASSAGER')) AS exemples(email, role)
), ajouts AS (
    INSERT INTO utilisateur (email, mot_de_passe, role, actif)
    SELECT email, crypt(mdp, gen_salt('bf', 12)), role, true FROM comptes
    ON CONFLICT (email) DO NOTHING
    RETURNING email
)
SELECT email, mdp FROM comptes JOIN ajouts USING (email);
```

Cet exemple utilise [pgcrypto](https://www.postgresql.org/docs/16/pgcrypto.html). La création des **comptes** reste réservée à l'administration de la base. Pour rattacher un profil déjà existant, renseigner sa clé étrangère `conducteur_id` ou `passager_id` dans le compte correspondant après avoir vérifié son propriétaire.

4. Dans [Swagger UI](http://localhost:8081/swagger-ui/index.html), appeler `POST /api/auth/login` avec le mot de passe obtenu. Le champ `password` est aussi accepté pour `motDePasse`.

```json
{
  "email": "hamid@maroute.ma",
  "motDePasse": "<mot de passe du compte>"
}
```

La réponse HTTP 200 contient deux valeurs à garder privées.

```json
{
  "accessToken": "<JWT signé>",
  "refreshToken": "<valeur aléatoire à usage unique>"
}
```

5. Dans **Authorize**, coller uniquement la valeur de `accessToken`. Swagger ajoute le préfixe Bearer. Pour un compte sans profil, créer **son profil** une seule fois, avec l'adresse du compte et la route de son rôle.

```http
POST /api/conducteurs
Authorization: Bearer <accessToken de Hamid>
Content-Type: application/json

{"nom":"Alaoui","prenom":"Hamid","email":"hamid@maroute.ma","telephone":"0600000001","numeroPermis":"P-1001"}
```

```http
POST /api/passagers
Authorization: Bearer <accessToken de Salma>
Content-Type: application/json

{"nom":"Amrani","prenom":"Salma","email":"salma@maroute.ma","telephone":"0600000002"}
```

Chaque requête recharge les liens de profil. Le même JWT permet donc d'utiliser le profil dès sa création. Une modification ultérieure de l'adresse de contact du profil laisse l'adresse de connexion du compte inchangée.

## Flux de connexion, accès, renouvellement et déconnexion

```mermaid
sequenceDiagram
    participant C as Client
    participant A as API Spring Security
    participant B as PostgreSQL
    C->>A: POST /api/auth/login (email, motDePasse)
    A->>B: Charger le compte et son profil
    A->>A: Vérifier BCrypt et le statut actif
    A->>B: Enregistrer SHA-256(R1), expiration et compte
    A-->>C: 200 accessToken A1 et refreshToken R1
    C->>A: GET /api/passagers avec Bearer A1
    A->>A: Vérifier signature, émetteur et expiration
    A->>B: Relire le compte, son rôle et son profil
    A->>A: Contrôler les droits
    A-->>C: 200 liste des profils publics
    C->>A: GET /api/passagers après expiration de A1
    A-->>C: 401
    C->>A: POST /api/auth/refresh (R1)
    A->>B: Verrouiller R1 par empreinte, vérifier expiration et compte
    A->>B: Supprimer R1 et enregistrer SHA-256(R2) en une transaction
    A-->>C: 200 accessToken A2 et refreshToken R2
    C->>A: GET /api/passagers avec Bearer A2
    A-->>C: 200
    C->>A: POST /api/auth/logout (R2)
    A->>B: Supprimer l'empreinte de R2
    A-->>C: 204
```

Les routes `POST /api/auth/refresh` et `POST /api/auth/logout` attendent le même corps JSON.

```json
{"refreshToken":"<dernier refresh token reçu>"}
```

| Jeton | Durée par défaut | Configuration | Usage |
| --- | --- | --- | --- |
| Access token | 15 minutes | `JWT_EXPIRATION_MS=900000` | Accès aux ressources protégées |
| Refresh token | 7 jours à chaque émission | `JWT_REFRESH_EXPIRATION_MS=604800000` | Renouvellement ou révocation |

Le refresh token est une valeur opaque de 32 octets aléatoires encodée en Base64URL. Le serveur recherche l'empreinte SHA-256 et verrouille la ligne jusqu'à la fin de la transaction. Deux appels concurrents avec la même valeur ne peuvent pas tous deux la consommer. Après un renouvellement, remplacer **les deux jetons** côté client. Toute réutilisation de l'ancien refresh token renvoie 401.

Le logout révoque le refresh token transmis. Le client supprime ses deux jetons. Un JWT déjà délivré reste valide jusqu'à son expiration si le compte reste actif et son identité inchangée. Passer `utilisateur.actif` à `false` bloque la connexion, les accès et le renouvellement dès la prochaine requête.

## Structure et vérification du JWT

Maroute émet un [JWT signé](https://www.rfc-editor.org/rfc/rfc7519.html) composé de trois segments en Base64URL séparés par des points, `header.payload.signature`.

| Segment | Contenu |
| --- | --- |
| Header | Algorithme de signature `alg=HS256` |
| Payload | Émetteur `iss=maroute`, identifiant stable du **compte** `sub`, `email`, `role`, date d'émission `iat`, expiration `exp`, identifiant unique du JWT `jti` |
| Signature | HMAC-SHA256 calculé sur les deux premiers segments avec la clé du serveur. Toute modification des données signées invalide la signature. |

Le header et le payload sont lisibles. Ils ne contiennent ni mot de passe ni refresh token.

### Rôle du filtre dans la Security Filter Chain

1. **Authentification**. [JwtAuthenticationFilter](../src/main/java/com/exemple/maroute/security/JwtAuthenticationFilter.java) s'exécute avant `UsernamePasswordAuthenticationFilter` dans la [chaîne Spring Security](https://docs.spring.io/spring-security/reference/servlet/architecture.html). Il lit le Bearer, vérifie le JWT puis recharge le compte par `sub`. Si le compte est actif et que l'adresse et le rôle correspondent, il place le principal et ses autorités dans le `SecurityContext` de la requête. Sans authentification valide, les routes protégées répondent 401.
2. **Autorisation**. [SecurityConfig](../src/main/java/com/exemple/maroute/security/SecurityConfig.java) vérifie le rôle selon la route et la méthode HTTP. Les contrôleurs reprennent l'identifiant du profil lié au compte. Les contrôleurs et services comparent cet identifiant au propriétaire de la ressource. Un refus produit un 403.
3. **Fin de requête**. La politique [STATELESS](https://docs.spring.io/spring-security/reference/servlet/authentication/session-management.html) évite de conserver l'authentification dans une session HTTP. Les empreintes en base servent à la rotation et à la révocation.

### Basic Auth et JWT

Avec [Basic Auth](https://www.rfc-editor.org/rfc/rfc7617.html), le client présente à chaque requête l'identifiant et le mot de passe encodés en Base64. Dans Maroute, le client transmet le mot de passe à la connexion puis utilise un JWT signé de courte durée. Les deux mécanismes peuvent fonctionner sans session et nécessitent un transport chiffré. Basic Auth et le formulaire de connexion sont désactivés.

## Droits et propriété

| Ressource | CONDUCTEUR | PASSAGER |
| --- | --- | --- |
| Profil par identifiant | Lire et modifier son profil conducteur | Lire et modifier son profil passager |
| Listes et recherches de profils | Lire les identifiants, noms et prénoms | Même accès |
| Véhicules | Ajouter, lister, lire et modifier ses véhicules | Aucun accès |
| Trajets | Publier avec son véhicule, consulter, terminer et annuler ses trajets | Rechercher et consulter les trajets, sans les données privées du véhicule et du conducteur |
| Réservations | Lire les réservations de ses trajets | Réserver, lire son historique et annuler ses réservations |

Les champs ou paramètres historiques `conducteurId` et `passagerId` qui désignaient l'auteur de l'action sont facultatifs. Si fournis, ils doivent correspondre au profil authentifié. Les identifiants de ressources dans les chemins restent obligatoires. Par exemple, `PATCH /api/trajets/42/annuler` utilise le conducteur authentifié et vérifie qu'il possède le trajet 42.

## Erreurs

Un JWT absent, invalide ou expiré, un compte désactivé, des identifiants incorrects ou un refresh token inconnu, expiré ou consommé entraînent un **401**. Un rôle incompatible ou une ressource privée appartenant à un autre utilisateur entraînent un **403**. Un corps JSON mal formé ou incomplet relève de la validation HTTP 400.

```json
{
  "timestamp": "2026-12-13T10:30:00",
  "code": 403,
  "type": "FORBIDDEN",
  "message": "Accès interdit",
  "chemin": "/api/vehicules/5"
}
```
