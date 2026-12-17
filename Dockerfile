FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /project
COPY backend/pom.xml backend/pom.xml
COPY backend/src backend/src
COPY frontend frontend
COPY database/photos database/photos
RUN mvn -B -ntp -f backend/pom.xml clean package

FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
RUN groupadd --system campus && useradd --system --gid campus campus && mkdir /app/uploads && chown campus:campus /app/uploads
COPY --from=build /project/backend/target/campus-lost-found-1.0.0.jar app.jar
USER campus:campus
EXPOSE 8080
ENTRYPOINT ["java", "-Dfile.encoding=UTF-8", "-Djava.awt.headless=true", "-jar", "/app/app.jar"]
