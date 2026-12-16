# ==========================================
# Étape 1 : Compilation avec Maven & JDK 17
# ==========================================
FROM maven:3.9.9-eclipse-temurin-17-alpine AS build

WORKDIR /app

# Mise en cache des dépendances Maven tant que pom.xml ne change pas
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Copie du code source et génération du JAR exécutable
COPY src ./src
RUN mvn clean package -DskipTests -B

# ==========================================
# Étape 2 : Image légère d'exécution (JRE 17)
# ==========================================
FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

# Exécution avec un utilisateur non-root par sécurité
RUN addgroup -S spring && adduser -S spring -G spring \
    && mkdir -p /app/logs \
    && chown -R spring:spring /app

COPY --from=build --chown=spring:spring /app/target/*.jar app.jar

USER spring

EXPOSE 8081

ENTRYPOINT ["java", "-jar", "app.jar"]
