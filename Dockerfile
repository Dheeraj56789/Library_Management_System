FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN apk add --no-cache maven && mvn -B clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S librasphere && adduser -S librasphere -G librasphere
COPY --from=build /app/target/libra-sphere-1.0.0.jar app.jar
RUN mkdir -p /app/uploads/covers && chown -R librasphere:librasphere /app
USER librasphere
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
