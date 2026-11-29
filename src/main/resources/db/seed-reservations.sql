-- Données de démonstration : réservations conformes aux règles de ReservationServiceImpl
-- - passager, trajet et points existants (montée et descente appartiennent au même trajet)
-- - ordre(montee) < ordre(descente)
-- - montant_total = (prix_depuis_depart(descente) - prix_depuis_depart(montee)) * nombre_places
-- - pas de doublon CONFIRMEE pour un même passager / trajet
-- - somme des places CONFIRMEE <= places_proposees du trajet (sinon le trajet passe COMPLET)

INSERT INTO reservations (id, date_reservation, montant_total, nombre_places, statut,
                          passager_id, point_montee_id, point_descente_id, trajet_id)
VALUES
    -- Trajet 3 : Casablanca -> Safi (90) : 1 place, 90 DH
    (1, NOW(),  90.00, 1, 'CONFIRMEE', 2, 9,  10, 3),
    -- Trajet 3 : Casablanca -> Agadir (150) : 1 place, 150 DH
    (2, NOW(), 150.00, 1, 'CONFIRMEE', 1, 9,  11, 3),
    -- Trajet 4 : Rabat -> Fes (90) : 2 places, 180 DH -> trajet complet
    (3, NOW(), 180.00, 2, 'CONFIRMEE', 3, 12, 14, 4),
    -- Trajet 5 : Marrakech -> Tanger (260) : 1 place, 260 DH
    (4, NOW(), 260.00, 1, 'CONFIRMEE', 4, 15, 17, 5),
    -- Trajet 1 : annulée, elle ne compte pas dans les places occupées
    (5, '2026-11-20 10:30:00', 40.00, 1, 'ANNULEE', 5, 1, 2, 1)
ON CONFLICT (id) DO NOTHING;

-- Le service passe le trajet en COMPLET dès que toutes les places sont réservées
UPDATE trajets
SET statut = 'COMPLET'
WHERE id = 4
  AND (SELECT coalesce(sum(nombre_places), 0)
       FROM reservations
       WHERE trajet_id = 4 AND statut = 'CONFIRMEE') = places_proposees;

SELECT setval(pg_get_serial_sequence('reservations', 'id'),
              (SELECT max(id) FROM reservations));
