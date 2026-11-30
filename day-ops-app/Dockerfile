# Backend image. Build context is the day-ops/ folder (the parent pom):
#   docker build -f day-ops-app/Dockerfile -t dayops-backend .
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /src
COPY pom.xml .
COPY day-ops-model day-ops-model
COPY day-ops-dao day-ops-dao
COPY day-ops-ai day-ops-ai
COPY day-ops-service day-ops-service
COPY day-ops-web day-ops-web
COPY day-ops-app day-ops-app
RUN mvn -B -q -DskipTests package

FROM eclipse-temurin:25-jre
RUN useradd --system --uid 10001 --no-create-home dayops
WORKDIR /app
COPY --from=build /src/day-ops-app/target/day-ops-app-*.jar app.jar
USER 10001
EXPOSE 8080
# Container-aware heap sizing; all behaviour is configured through environment variables (see infra/).
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
