CREATE TABLE movies (
    id VARCHAR(10) PRIMARY KEY,
    title VARCHAR(100) NOT NULL,
    year INTEGER NOT NULL,
    director VARCHAR(100) NOT NULL
);

CREATE TABLE stars (
    id VARCHAR(10) PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    birthYear INTEGER
);

CREATE TABLE stars_in_movies (
    starId VARCHAR(10) NOT NULL REFERENCES stars(id),
    movieId VARCHAR(10) NOT NULL REFERENCES movies(id),
    PRIMARY KEY (starId, movieId)
);

CREATE TABLE genres (
    id SERIAL PRIMARY KEY,
    name VARCHAR(32) NOT NULL
);

CREATE TABLE genres_in_movies (
    genreId INTEGER NOT NULL REFERENCES genres(id),
    movieId VARCHAR(10) NOT NULL REFERENCES movies(id),
    PRIMARY KEY (genreId, movieId)
);

CREATE TABLE creditcards (
    id VARCHAR(20) PRIMARY KEY,
    firstName VARCHAR(50) NOT NULL,
    lastName VARCHAR(50) NOT NULL,
    expiration DATE NOT NULL
);

CREATE TABLE customers (
    id SERIAL PRIMARY KEY,
    firstName VARCHAR(50) NOT NULL,
    lastName VARCHAR(50) NOT NULL,
    ccId VARCHAR(20) NOT NULL REFERENCES creditcards(id),
    address VARCHAR(200) NOT NULL,
    email VARCHAR(50) NOT NULL,
    password VARCHAR(20) NOT NULL
);

CREATE TABLE sales (
    id SERIAL PRIMARY KEY,
    customerId INTEGER NOT NULL REFERENCES customers(id),
    movieId VARCHAR(10) NOT NULL REFERENCES movies(id),
    saleDate DATE NOT NULL
);

CREATE TABLE ratings (
    movieId VARCHAR(10) PRIMARY KEY REFERENCES movies(id),
    rating FLOAT NOT NULL,
    numVotes INTEGER NOT NULL
);

CREATE TABLE employees (
    email VARCHAR(50) PRIMARY KEY,
    password VARCHAR(20) NOT NULL,
    fullname VARCHAR(100)
);
INSERT INTO employees (email, password, fullname)
VALUES ('classta@email.edu', 'classta', 'TA CS122B');

-- Phase 6: indexes for faster queries (see README, "Phase 6: Performance")
-- pg_trgm lets PostgreSQL use an index for ILIKE '%text%' searches.
CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- The genres and the cast of a page of movies are read by movieId (the primary keys start with genreId / starId)
CREATE INDEX IF NOT EXISTS genres_in_movies_movieid_idx ON genres_in_movies (movieId);
CREATE INDEX IF NOT EXISTS stars_in_movies_movieid_idx ON stars_in_movies (movieId);

-- Advanced search: title, director and star name contain the typed text
CREATE INDEX IF NOT EXISTS movies_title_trgm_idx ON movies USING gin (title gin_trgm_ops);
CREATE INDEX IF NOT EXISTS movies_director_trgm_idx ON movies USING gin (director gin_trgm_ops);
CREATE INDEX IF NOT EXISTS stars_name_trgm_idx ON stars USING gin (name gin_trgm_ops);

-- Full text search and autocomplete on the title
CREATE INDEX IF NOT EXISTS movies_title_fts_idx ON movies USING gin (to_tsvector('simple', title));

-- Lists sorted by title (the default order), and looking up a star by its exact name
CREATE INDEX IF NOT EXISTS movies_title_sort_idx ON movies ((lower(title) COLLATE "C"), id);
CREATE INDEX IF NOT EXISTS stars_name_idx ON stars (name);

-- Customer login looks the customer up by email
CREATE INDEX IF NOT EXISTS customers_email_idx ON customers (email);


-- Phase 7: browsing history for the movie recommendations (see README, "Phase 7: Recommendations")
-- One row per customer and movie: viewedAt is the last time the customer opened the movie.
CREATE TABLE IF NOT EXISTS browsing_history (
    customerId INTEGER NOT NULL REFERENCES customers(id),
    movieId VARCHAR(10) NOT NULL REFERENCES movies(id),
    viewedAt TIMESTAMP NOT NULL DEFAULT NOW(),
    PRIMARY KEY (customerId, movieId)
);
CREATE INDEX IF NOT EXISTS browsing_history_customer_idx ON browsing_history (customerId, viewedAt DESC);