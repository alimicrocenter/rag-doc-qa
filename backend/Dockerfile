# 1. Build the app and unpack the jar: unpacked, it starts faster on a slow server
FROM maven:3.10-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src src
RUN mvn -B -ntp package -DskipTests
RUN java -Djarmode=tools -jar target/*.jar extract --destination out --application-filename app.jar

# 2. Run it, without Maven and the source code
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/out .
ENV SPRING_PROFILES_ACTIVE=prod
USER nobody
# For the small server: faster start, 40 % of the memory for the app's data, close unused connections after 30 seconds
CMD ["java", "-XX:TieredStopAtLevel=1", "-XX:MaxRAMPercentage=40", "-Dreactor.netty.pool.maxIdleTime=30000", "-jar", "app.jar"]