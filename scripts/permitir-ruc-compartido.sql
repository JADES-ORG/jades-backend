BEGIN;

DO $$
DECLARE
    tabla regclass := to_regclass('tienda');
    columna smallint;
    restriccion record;
    indice record;
BEGIN
    IF tabla IS NULL THEN
        RAISE EXCEPTION 'No se encontró la tabla tienda; verifica la base de datos y el esquema';
    END IF;

    SELECT attnum INTO STRICT columna
    FROM pg_attribute
    WHERE attrelid = tabla AND attname = 'documento_tienda' AND NOT attisdropped;

    FOR restriccion IN
        SELECT conname
        FROM pg_constraint
        WHERE conrelid = tabla AND contype = 'u'
          AND conkey = ARRAY[columna]::smallint[]
    LOOP
        EXECUTE format('ALTER TABLE %s DROP CONSTRAINT %I', tabla, restriccion.conname);
    END LOOP;

    FOR indice IN
        SELECT i.indexrelid::regclass AS nombre
        FROM pg_index i
        WHERE i.indrelid = tabla AND i.indisunique AND NOT i.indisprimary
          AND i.indnkeyatts = 1 AND i.indkey[0] = columna
          AND NOT EXISTS (SELECT 1 FROM pg_constraint c WHERE c.conindid = i.indexrelid)
    LOOP
        EXECUTE format('DROP INDEX %s', indice.nombre);
    END LOOP;
END $$;

COMMIT;
