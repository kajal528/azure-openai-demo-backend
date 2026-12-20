# ---- Stage 1: build the jar ----
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
# Download dependencies first so they are cached between builds
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -DskipTests package

# ---- Stage 2: small runtime image ----
FROM eclipse-temurin:17-jre
WORKDIR /app

# Run as a normal user, not root
RUN useradd --system --create-home app \
 && mkdir -p /data/uploads \
 && chown -R app:app /data
USER app

COPY --from=build /build/target/*.jar app.jar

ENV SPRING_PROFILES_ACTIVE=prod \
    APP_STORAGE_PATH=/data/uploads \
    JAVA_TOOL_OPTIONS="-Xmx512m"

EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]