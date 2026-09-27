# IMDb Movie Rental Web Application

## Overview

A full-stack web application for browsing, searching, and renting movies using the IMDb dataset.

## Team

- Amira Alsaif
- Hailah Alghanam
- Manar Alrazin
- Waad Alqahtani

## Technology Stack

| Layer | Technology |
|---|---|
| Frontend | Angular |
| Backend | Play Framework (Scala) |
| Database | PostgreSQL |

## Project Structure

SWE381/
├── backend/        # Play Framework + Scala backend
├── frontend/       # Angular frontend
├── DB/             # Database schema and data-loading scripts
├── config/         # Environment configuration example
└── README.md

## Database Setup

Database files are located in:

DB/
├── database-schema.sql
└── data-loading.sql

Setup steps:

1. Install PostgreSQL.
2. Create a local database named `moviedb`.
3. Run `DB/database-schema.sql`.
4. Run `DB/data-loading.sql`.
5. Verify the data using:

SELECT COUNT(*) FROM movies;

Expected result:

### Database Schema

The database schema includes the movie-related tables required by the application, as well as an `employees` table for the employee dashboard functionality.

For the complete database schema, including tables, columns, primary keys, and foreign keys, see [`database-schema.sql`](DB/database-schema.sql). 

## Environment Configuration

Sensitive values must not be committed to GitHub.

Reference file:

config/config.example.env

Required environment variables:

DB_DRIVER  
DB_URL  
DB_USER  
DB_PASSWORD

Each developer must define these values locally before running the backend.

Backend configuration file:

backend/conf/application.conf

## Backend

Backend path:

backend/

Main configuration:

backend/conf/application.conf

Routes:

backend/conf/routes

Controllers:

backend/app/controllers/

Run the backend from:

backend/

Command:

sbt run

## Frontend

Frontend path:

frontend/

Main Angular source:

frontend/src/

Local environment configuration:

frontend/src/environments/environment.ts

Reference environment file:

frontend/src/environments/environment.example.ts

Install dependencies:

npm install

Run the frontend:

npm start

## Current Integration

Angular Frontend
↓ HTTP
Play Framework Backend
↓ JDBC
PostgreSQL Database

Health endpoint used to verify frontend-backend connectivity:

GET /health
