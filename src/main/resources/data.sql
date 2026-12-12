INSERT INTO slot (starts_at, ends_at)
SELECT v.starts_at, v.ends_at
FROM (VALUES
  ('2030-01-15T10:00:00Z'::timestamptz, '2030-01-15T10:45:00Z'::timestamptz),
  ('2030-01-15T11:00:00Z'::timestamptz, '2030-01-15T11:45:00Z'::timestamptz),
  ('2030-01-15T14:00:00Z'::timestamptz, '2030-01-15T14:45:00Z'::timestamptz)
) AS v(starts_at, ends_at)
WHERE NOT EXISTS (SELECT 1 FROM slot);
