# Etapa 1: compila el jar. Las pruebas de este proyecto levantan el contexto
# completo y necesitan la base, así que el build de la imagen las omite.
FROM maven:3.9-eclipse-temurin-17 AS build
ENV MAVEN_ARGS=
WORKDIR /app
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src src
RUN mvn -q package -DskipTests

# Etapa 2: imagen mínima. JasperReports necesita fuentes para los PDF.
FROM eclipse-temurin:17-jre
RUN apt-get update && apt-get install -y --no-install-recommends \
      libfreetype6 fontconfig \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar", "--spring.profiles.active=prod"]
