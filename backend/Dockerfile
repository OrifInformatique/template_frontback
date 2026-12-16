# Base stage
FROM maven:3.9-amazoncorretto-25-alpine AS base
WORKDIR /app

# Copy only the POM files first (the application's and the template's parent)
COPY pom.xml .
COPY template/pom.xml template/

# Download dependencies
RUN mvn dependency:go-offline -B

# Development stage
FROM base AS dev
# Copy the downloaded dependencies from the base stage
COPY --from=base /root/.m2 /root/.m2
# Copy the rest of your application code
COPY . .
CMD ["mvn", "spring-boot:run", "-DskipTests"]

# Testing stage
FROM base AS test
COPY . .
CMD ["mvn", "test"]
