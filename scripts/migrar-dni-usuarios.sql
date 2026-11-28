BEGIN;
ALTER TABLE usuario ADD COLUMN IF NOT EXISTS dni_usuario varchar(8);
LOCK TABLE usuario, cliente IN SHARE ROW EXCLUSIVE MODE;

DO $$
BEGIN
    IF EXISTS (
        SELECT id_usuario FROM cliente WHERE id_usuario IS NOT NULL
        GROUP BY id_usuario HAVING count(DISTINCT dni_cliente) > 1
    ) THEN
        RAISE EXCEPTION 'Una cuenta tiene fichas con diferentes DNI. Revisar manualmente antes de migrar.';
    END IF;
    IF EXISTS (
        SELECT dni_cliente FROM cliente WHERE id_usuario IS NOT NULL
        GROUP BY dni_cliente HAVING count(DISTINCT id_usuario) > 1
    ) THEN
        RAISE EXCEPTION 'Un DNI está asociado a varias cuentas. Revisar manualmente antes de migrar.';
    END IF;
    IF EXISTS (
        SELECT 1 FROM cliente c JOIN usuario u ON u.id_usuario = c.id_usuario
        WHERE u.rol = 'CLIENTE' AND (c.dni_cliente !~ '^[0-9]{8}$'
            OR (u.dni_usuario IS NOT NULL AND u.dni_usuario <> c.dni_cliente))
    ) THEN
        RAISE EXCEPTION 'DNI inválido o incompatible con el usuario. Revisar manualmente.';
    END IF;
END $$;

UPDATE usuario u
SET dni_usuario = f.dni
FROM (SELECT id_usuario, min(dni_cliente) AS dni FROM cliente
      WHERE id_usuario IS NOT NULL GROUP BY id_usuario) f
WHERE u.id_usuario = f.id_usuario AND u.rol = 'CLIENTE' AND u.dni_usuario IS NULL;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid = 'usuario'::regclass AND conname = 'uk_usuario_dni') THEN
        ALTER TABLE usuario ADD CONSTRAINT uk_usuario_dni UNIQUE (dni_usuario);
    END IF;
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS uk_usuario_correo_normalizado ON usuario (lower(correo_usuario));
COMMIT;
