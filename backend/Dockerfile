# JobLeaf backend image (used by Render; works on any Docker host).
# Build from the backend folder:  docker build -t jobleaf-backend .
# Run (all settings come from environment variables, see docker/.env.example):
#   docker run --env-file docker/.env -p 8080:8080 jobleaf-backend

# ---- 1. Build: compiles all modules (model, application, apis with the generated OpenAPI code, infrastructure) ----
FROM eclipse-temurin:25-jdk AS build
WORKDIR /build

COPY . .
# Tests run in the GitHub pipeline before anything reaches production, not again here
RUN chmod +x mvnw && ./mvnw -B -q -DskipTests package

# ---- 2. Run: only the Java runtime and the jar, as a user without root rights ----
FROM eclipse-temurin:25-jre
WORKDIR /app
RUN groupadd --system jobleaf && useradd --system --gid jobleaf --no-create-home jobleaf

COPY --from=build /build/infrastructure/target/job-leaf.jar app.jar
USER jobleaf

# Render passes the port in PORT (server.port=${PORT}); 8080 is only the usual value, for documentation
EXPOSE 8080
# Use up to 75% of the container's memory for the Java heap (the free Render plan has 512 MB)
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
