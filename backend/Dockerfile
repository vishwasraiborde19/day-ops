# Backend image. Build context is the backend/ folder:  docker build -t dayops-backend backend
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY . .
RUN mvn -B -q -DskipTests package

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 --no-create-home dayops
WORKDIR /app
COPY --from=build /src/app-bootstrap/target/app-bootstrap-*.jar app.jar
USER 10001
EXPOSE 8080
# Container-aware heap sizing; all behaviour is configured through environment variables (see infra/).
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
