# IMDb Movie Rental Web Application

## Overview

A web application for browsing, searching, and renting movies based on the IMDb database.

## Team

- Amira Alsaif
- Hailah Alghanam
- Manar Alrazin
- Waad Alqahtani

## Technology Stack

| Layer | Technology |
|-------|-----------|
| Frontend | Angular 2+ |
| Backend | Play Framework (Scala) |
| Database | PostgreSQL |



## Database

The project uses PostgreSQL as its database management system.

Database-related files are located in the `DB/` directory:

- [`database-schema.sql`](DB/database-schema.sql) – Defines the database schema, including tables, columns, primary keys, and foreign keys.
- [`data-loading.sql`](DB/data-loading.sql) – Populates the database with the provided movie dataset.

### Database Setup

1. Install PostgreSQL.
2. Create a local database named `moviedb`.
3. Run `database-schema.sql` to create the required tables.
4. Run `data-loading.sql` to populate the tables with the movie dataset.

For the complete database schema, see [`database-schema.sql`](DB/database-schema.sql).  

## Environment Configuration

Sensitive configuration values, such as database credentials, must not be committed to the repository.

Database connectivity requires the following configuration values:

- `DB_HOST`
- `DB_PORT`
- `DB_NAME`
- `DB_USER`
- `DB_PASSWORD`

Each developer must configure these values locally using their own PostgreSQL environment.

The backend configuration will use these values when establishing the database connection.

-
