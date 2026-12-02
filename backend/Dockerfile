FROM eclipse-temurin:21-jre-jammy

WORKDIR /opt/collegeconnect

COPY target/collegeconnect-backend-0.0.1-SNAPSHOT.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/opt/collegeconnect/app.jar"]
