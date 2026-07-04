# Build from repository root:
#   docker build -f api-services/arivoli-auth-service/Dockerfile .

FROM eclipse-temurin:21-jdk-alpine AS build

WORKDIR /build

COPY frameworks/arivoli-maan-core /build/frameworks/arivoli-maan-core
COPY frameworks/arivoli-maan-web /build/frameworks/arivoli-maan-web
COPY frameworks/arivoli-maan-data /build/frameworks/arivoli-maan-data
COPY frameworks/arivoli-maan-security /build/frameworks/arivoli-maan-security
COPY api-services/arivoli-auth-service /build/api-services/arivoli-auth-service

WORKDIR /build/api-services/arivoli-auth-service

RUN java -Dorg.gradle.appname=gradlew -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain bootJar -x test --no-daemon

FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

RUN addgroup -S spring && adduser -S spring -G spring
USER spring:spring

COPY --from=build /build/api-services/arivoli-auth-service/build/libs/*.jar app.jar

EXPOSE 8081

ENTRYPOINT ["java", \
  "-XX:+UseContainerSupport", \
  "-XX:MaxRAMPercentage=75.0", \
  "-jar", "/app/app.jar"]
