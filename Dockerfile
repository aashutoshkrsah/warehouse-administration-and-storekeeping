# Single free Render web service: Angular (static) served by Spring Boot, API at /api
# Stage 1: build Angular
FROM node:22-alpine AS frontend
WORKDIR /app/frontend
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
# Same-origin API in production (no localhost, no CORS needed)
RUN sed -i "s|http://localhost:8080/api|/api|g" src/environments/environment.ts src/environments/environment.production.ts \
 && npm run build

# Stage 2: build Spring Boot with Angular output as static resources
FROM maven:3.9-eclipse-temurin-21 AS backend
WORKDIR /app
COPY backend/ ./backend/
COPY --from=frontend /app/frontend/dist/frontend/browser/ ./backend/src/main/resources/static/
WORKDIR /app/backend
RUN mvn -q -DskipTests package

# Stage 3: run (tuned for Render free 512 MB RAM)
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=backend /app/backend/target/*.jar app.jar
ENV JAVA_TOOL_OPTIONS="-Xms64m -Xmx256m -XX:MaxMetaspaceSize=128m -XX:+UseSerialGC"
EXPOSE 8080
CMD ["sh", "-c", "java -jar app.jar --server.port=${PORT:-8080}"]
