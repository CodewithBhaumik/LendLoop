# --- Build stage: package the Spring Boot application with the Maven wrapper ---
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src src
# The cache mount keeps downloaded Maven dependencies between builds.
RUN --mount=type=cache,target=/root/.m2 chmod +x mvnw && ./mvnw -B -q package -DskipTests

# --- Run stage: only the Java runtime and the jar ---
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --create-home lendloop && mkdir -p /app/uploads && chown lendloop /app/uploads
COPY --from=build /app/target/lendloop.jar app.jar
USER lendloop
ENV UPLOADS_DIR=/app/uploads
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
