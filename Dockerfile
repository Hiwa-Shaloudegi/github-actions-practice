# Stage 1: Download the Dependency
FROM eclipse-temurin:21-jdk-alpine AS deps

RUN apk add --no-cache maven

WORKDIR /build

COPY pom.xml .

RUN mvn dependency:go-offline

# Stage 2: Build the Application
FROM deps AS builder

COPY src ./src

RUN mvn clean package -DskipTests

# Stage 3: Create a Runtime Image
FROM eclipse-temurin:21-jre-alpine AS runtime

WORKDIR /app

ARG JAR_FILE=*.jar

COPY --from=builder /build/target/${JAR_FILE} app.jar

ENTRYPOINT ["java", "-jar", "app.jar"]