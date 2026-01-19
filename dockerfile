# Use Gradle to build the application
FROM gradle:8.7.0-jdk17 AS build
WORKDIR /app
COPY . .
RUN gradle build -x test

# Use OpenJDK 17 for running the app
FROM eclipse-temurin:17-jdk-jammy
WORKDIR /app
COPY --from=build /app/build/libs/*.jar app.jar

# Expose the default Spring Boot port
EXPOSE 5679

# Run the application
ENTRYPOINT ["java", "-jar", "app.jar"]