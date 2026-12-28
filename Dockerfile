FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
COPY src/ src/
RUN mvn clean package -DskipTests

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /build/target/evortak-web-*.jar app.jar
USER 10001:10001
ENTRYPOINT ["sh", "-c", "exec java -Dserver.port=\"${PORT:-8080}\" -jar app.jar"]
