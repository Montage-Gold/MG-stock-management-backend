-- V5 : langue de l'interface mémorisée dans le profil utilisateur (CDC 3.10).
-- Français par défaut ; valeurs acceptées : fr, en.
ALTER TABLE users ADD COLUMN language varchar(5) NOT NULL DEFAULT 'fr';
