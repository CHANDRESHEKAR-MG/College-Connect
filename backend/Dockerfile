FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
COPY src src
RUN mvn -q -DskipTests package

FROM eclipse-temurin:21-jre-jammy
RUN addgroup --system collegeconnect && adduser --system --ingroup collegeconnect collegeconnect
WORKDIR /opt/collegeconnect
COPY --from=build --chown=collegeconnect:collegeconnect /workspace/target/collegeconnect-backend-*.jar app.jar
USER collegeconnect
EXPOSE 8080
ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-jar", "/opt/collegeconnect/app.jar"]
