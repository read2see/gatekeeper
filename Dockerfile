FROM eclipse-temurin:17-jdk-jammy AS build

WORKDIR /workspace

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY src/ src/

RUN chmod +x mvnw && ./mvnw -DskipTests package

FROM eclipse-temurin:17-jdk-jammy

# create temporary drive
VOLUME /tmp

# expose port 8080 for spring boot
EXPOSE 8080

# create app dir
RUN mkdir -p /app/

# create logs dir
RUN mkdir -p /app/logs/

# create avatar storage dir
RUN mkdir -p /app/data/avatars

# copy gatekeeper jar
COPY --from=build /workspace/target/gatekeeper-0.0.1-SNAPSHOT.jar /app/app.jar

# run the .jar file with the active profile dev
ENTRYPOINT ["java","-Djava.security.egd=file:/dev/./urandom","-Dspring.profiles.active=dev","-jar","/app/app.jar"]
