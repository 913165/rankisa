FROM eclipse-temurin:25-jdk AS build

WORKDIR /workspace

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw

COPY src/ src/
COPY data/ data/
RUN ./mvnw -B -ntp -DskipTests package

FROM eclipse-temurin:25-jre

WORKDIR /app

COPY --from=build /workspace/target/RANKISA-*.jar /app/app.jar
COPY --from=build /workspace/data/ /app/data/
RUN mkdir -p /app/logs

EXPOSE 80 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
