SET ROLE biblioteca_owner;

ALTER TABLE libro ADD COLUMN activo boolean NOT NULL DEFAULT true,
                  ADD COLUMN color varchar(7) NOT NULL DEFAULT '#3F6450';
ALTER TABLE autor ADD COLUMN activo boolean NOT NULL DEFAULT true;
ALTER TABLE circulo_lectura ADD COLUMN activo boolean NOT NULL DEFAULT true;
ALTER TABLE inscripcion_circulo ADD COLUMN confirmada boolean NOT NULL DEFAULT true;

RESET ROLE;
