# CollegeConnect AWS Deployment Guide

## Runtime architecture

- Run the Spring Boot container on ECS Fargate.
- Use RDS MySQL 8 for the application database.
- Store secrets in AWS Secrets Manager.
- Store supporting documents on encrypted EFS mounted by ECS.
- Terminate HTTPS at an Application Load Balancer.
- Restrict database and EFS security groups to ECS tasks.
- Route `/api/webhooks/whatsapp` through the load balancer only when the endpoint is approved for public Meta access.

## Build and publish

```powershell
cd backend
mvn clean package
docker build -t collegeconnect-backend .
```

Tag and push the image to an existing private Amazon ECR repository. Replace placeholders in `deploy/aws/ecs-task-definition.json` before registration.

## Required infrastructure

1. Create or select an AWS account and region.
2. Create an RDS MySQL 8 database and an empty `collegeconnect` schema.
3. Create Secrets Manager entries for database credentials, JWT signing secret, and WhatsApp credentials.
4. Create an encrypted EFS file system and mount targets.
5. Create ECS execution/task roles with least-privilege access.
6. Create a CloudWatch log group `/ecs/collegeconnect-backend`.
7. Create an Application Load Balancer and HTTPS certificate.
8. Create the ECS task and service.

## Required environment

Set `SPRING_PROFILES_ACTIVE=prod`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET_BASE64`. Configure WhatsApp variables only after Meta application review and template approval. Keep `WHATSAPP_ENABLED=false` until the delivery adapter and webhook endpoint have been tested.

## Database migration

Flyway runs automatically at application startup. Use an empty or reviewed RDS schema. Back up existing data before deployment. V1 through V7 are the current migration history and must not be renamed or modified after application.

## Health checks

- Public health endpoint: `GET /actuator/health`
- Public info endpoint: `GET /actuator/info`
- ECS container check should use `http://localhost:8080/actuator/health`

## Logging

Application logs are written to standard output and collected by ECS through `awslogs`. Do not log passwords, JWT values, WhatsApp tokens, or document contents.
