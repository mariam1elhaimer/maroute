-- Données de démonstration : trajets conformes aux règles de TrajetServiceImpl.publierTrajet
-- - conducteur et véhicule existants, le véhicule appartient au conducteur
-- - places_proposees <= capacite du véhicule
-- - depart dans le futur, premier prix = 0, heures et prix strictement croissants,
--   villes distinctes au sein d'un même trajet
-- - statut PUBLIE (ouvert à la réservation)

INSERT INTO trajets (id, date_depart, places_proposees, statut, ville_arrivee, ville_depart,
                     conducteur_id, vehicule_id)
VALUES
    (3, '2026-12-05 08:00:00', 3, 'PUBLIE', 'Agadir', 'Casablanca', 2, 3),
    (4, '2026-12-12 07:30:00', 2, 'PUBLIE', 'Fes', 'Rabat', 3, 4),
    (5, '2026-12-20 06:00:00', 4, 'PUBLIE', 'Tanger', 'Marrakech', 4, 5)
ON CONFLICT (id) DO NOTHING;

INSERT INTO points_arret (id, ordre, trajet_id, heure_passage, prix_depuis_depart, ville)
VALUES
    -- Trajet 3 : Casablanca -> Safi -> Agadir ( conducteur 2, Dacia Logan 3 places )
    (9,  0, 3, '2026-12-05 08:00:00',   0.00, 'Casablanca'),
    (10, 1, 3, '2026-12-05 11:30:00',  90.00, 'Safi'),
    (11, 2, 3, '2026-12-05 14:00:00', 150.00, 'Agadir'),

    -- Trajet 4 : Rabat -> Meknes -> Fes ( conducteur 3, Peugeot 208 3 places )
    (12, 0, 4, '2026-12-12 07:30:00',  0.00, 'Rabat'),
    (13, 1, 4, '2026-12-12 10:00:00', 60.00, 'Meknes'),
    (14, 2, 4, '2026-12-12 11:15:00', 90.00, 'Fes'),

    -- Trajet 5 : Marrakech -> Casablanca -> Tanger ( conducteur 4, Toyota Yaris 4 places )
    (15, 0, 5, '2026-12-20 06:00:00',   0.00, 'Marrakech'),
    (16, 1, 5, '2026-12-20 12:00:00', 180.00, 'Casablanca'),
    (17, 2, 5, '2026-12-20 17:30:00', 260.00, 'Tanger')
ON CONFLICT (id) DO NOTHING;

-- Garde les séquences alignées pour les prochaines insertions depuis l'application
SELECT setval(pg_get_serial_sequence('trajets', 'id'), (SELECT max(id) FROM trajets));
SELECT setval(pg_get_serial_sequence('points_arret', 'id'), (SELECT max(id) FROM points_arret));
