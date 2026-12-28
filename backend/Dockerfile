# Use lightweight Java 17 JDK base image
FROM eclipse-temurin:17-jdk-alpine

# Tess4J calls the system Tesseract engine. Keep OCR runtime available in the
# container and include English trained data (other language packs can be added).
RUN apk add --no-cache tesseract-ocr tesseract-ocr-data-eng
ENV TESSDATA_PREFIX=/usr/share/tessdata

WORKDIR /app

# The container is intended for deployment. Local development uses the local profile.
ENV SPRING_PROFILES_ACTIVE=prod

# Copy the built jar file from Maven target folder
COPY target/samayahr-0.0.1-SNAPSHOT.jar app.jar

# Expose the port Spring Boot runs on (default 8080)
EXPOSE 8080

# Command to run the Spring Boot app
ENTRYPOINT ["java", "-jar", "app.jar"]
