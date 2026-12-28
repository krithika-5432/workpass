# Step 1: build the website.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src/main src/main
RUN mvn -q -B -DskipTests package

# Step 2: a smaller image with only Java and the finished website.
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system workpass
COPY --from=build /build/target/workpass-*.jar workpass.jar
USER workpass
# Keeps Java inside the 512 MB of a free server.
ENV JAVA_TOOL_OPTIONS="-XX:+UseSerialGC -XX:MaxRAMPercentage=40 -Xss512k"
ENV SPRING_PROFILES_ACTIVE=demo,public
CMD ["java", "-jar", "workpass.jar"]
