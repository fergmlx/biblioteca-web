package com.biblioteca.backend.servlet;

import com.fasterxml.jackson.databind.JsonNode;
import java.sql.SQLException;
import java.util.Map;
import static com.biblioteca.backend.servlet.PortalServlet.*;
import static com.biblioteca.backend.servlet.PortalError.require;

final class PortalAdmin {
    static Reply ejecutar(String route, JsonNode d, PortalSql db, String admin) throws SQLException {
        String id = opt(d,"id");
        boolean create = route.startsWith("POST ");
        switch (route) {
            case "POST /admin/libros", "PUT /admin/libros" -> libro(db,d,create);
            case "POST /admin/autores", "PUT /admin/autores" -> autor(db,d,create);
            case "POST /admin/circulos", "PUT /admin/circulos" -> circulo(db,d,create);
            case "POST /admin/usuarios", "PUT /admin/usuarios" -> cuenta(db,d,create,admin);
            case "PUT /admin/libros/estado" -> updated(db.update("UPDATE libro SET activo=? WHERE id_libro=?",d.path("active").asBoolean(),id));
            case "PUT /admin/autores/estado" -> updated(db.update("UPDATE autor SET activo=? WHERE id_autor=?",d.path("active").asBoolean(),id));
            case "PUT /admin/circulos/estado" -> updated(db.update("UPDATE circulo_lectura SET activo=? WHERE id_circulo=?",d.path("active").asBoolean(),id));
            case "PUT /admin/usuarios/estado" -> {
                require(!admin.equals(id),409,"No puedes desactivar tu propia cuenta.");
                updated(db.update("UPDATE usuario SET membresia_activa=? WHERE id_usuario=?",d.path("active").asBoolean(),id));
            }
            case "POST /admin/paises", "PUT /admin/paises" -> {
                String code=text(d,"code").toUpperCase(java.util.Locale.ROOT);
                require(code.matches("[A-Z]{2}"),400,"El código ISO debe tener dos letras.");
                if (create) db.update("INSERT INTO pais(nombre,codigo_iso) VALUES(?,?)",text(d,"name"),code);
                else updated(db.update("UPDATE pais SET nombre=?,codigo_iso=? WHERE id_pais=?",text(d,"name"),code,id));
            }
            case "DELETE /admin/paises" -> updated(db.update("DELETE FROM pais WHERE id_pais=?",id));
            case "POST /admin/condiciones" -> db.update("INSERT INTO condicion_ejemplar(nombre,permite_prestamo) VALUES(?,?)",text(d,"name"),d.path("lendable").asBoolean());
            case "PUT /admin/condiciones" -> updated(db.update("UPDATE condicion_ejemplar SET nombre=?,permite_prestamo=? WHERE id_condicion_ejemplar=?",text(d,"name"),d.path("lendable").asBoolean(),id));
            case "DELETE /admin/condiciones" -> updated(db.update("DELETE FROM condicion_ejemplar WHERE id_condicion_ejemplar=?",id));
            case "POST /admin/participaciones" -> db.update("INSERT INTO tipo_participacion(nombre) VALUES(?)",text(d,"name"));
            case "PUT /admin/participaciones" -> updated(db.update("UPDATE tipo_participacion SET nombre=? WHERE id_tipo_participacion=? AND nombre<>'AUTOR'",text(d,"name"),id));
            case "DELETE /admin/participaciones" -> updated(db.update("DELETE FROM tipo_participacion WHERE id_tipo_participacion=? AND nombre<>'AUTOR'",id));
            case "POST /admin/creditos", "DELETE /admin/creditos" -> {
                String type=text(d,"typeId");
                require(db.value("SELECT nombre FROM tipo_participacion WHERE id_tipo_participacion=? AND nombre<>'AUTOR'",type)!=null,400,"Gestiona los autores principales desde la ficha del libro.");
                if (create) db.update("INSERT INTO libro_autor(id_libro,id_autor,id_tipo_participacion) VALUES(?,?,?)",text(d,"bookId"),text(d,"authorId"),type);
                else updated(db.update("DELETE FROM libro_autor WHERE id_libro=? AND id_autor=? AND id_tipo_participacion=?",text(d,"bookId"),text(d,"authorId"),type));
            }
            case "POST /admin/generos" -> db.update("INSERT INTO genero(nombre) VALUES(?)",text(d,"name"));
            case "PUT /admin/generos" -> updated(db.update("UPDATE genero SET nombre=? WHERE id_genero=?",text(d,"name"),id));
            case "DELETE /admin/generos" -> updated(db.update("DELETE FROM genero WHERE id_genero=?",id));
            case "POST /admin/ejemplares", "PUT /admin/ejemplares" -> {
                String book = text(d,"bookId");
                require(db.value("SELECT id_libro FROM libro WHERE id_libro=? FOR UPDATE", book)!=null,404,"Libro no encontrado.");
                String condition = db.value("SELECT id_condicion_ejemplar FROM condicion_ejemplar WHERE nombre=?",text(d,"condition"));
                require(condition!=null,400,"Condición desconocida.");
                if (create) db.update("""
                    INSERT INTO ejemplar(id_libro,num_ejemplar,codigo_inventario,ubicacion,id_condicion_ejemplar)
                    SELECT ?::uuid,coalesce(max(num_ejemplar),0)+1,?,?,?::smallint FROM ejemplar WHERE id_libro=?
                    """,book,text(d,"code"),text(d,"location"),condition,book);
                else updated(db.update("UPDATE ejemplar SET codigo_inventario=?,ubicacion=?,id_condicion_ejemplar=? WHERE id_libro=? AND num_ejemplar=?",
                    text(d,"code"),text(d,"location"),condition,book,text(d,"number")));
            }
            case "DELETE /admin/ejemplares" -> updated(db.update("DELETE FROM ejemplar WHERE id_libro=? AND num_ejemplar=?",text(d,"bookId"),text(d,"number")));
            case "PUT /admin/inscripciones" -> updated(db.update("UPDATE inscripcion_circulo SET confirmada=true WHERE id_inscripcion=? AND fecha_baja IS NULL AND NOT confirmada",id));
            case "PUT /admin/solicitudes" -> {
                if (d.path("approve").asBoolean()) {
                    db.value("SELECT fn_atender_solicitud(?::uuid,?::uuid,?::smallint,now()+interval '14 days')",id,admin,text(d,"copy"));
                    db.update("UPDATE solicitud_prestamo SET observaciones=? WHERE id_solicitud=?",opt(d,"notes"),id);
                } else updated(db.update("UPDATE solicitud_prestamo SET estado='RECHAZADA',observaciones=?,fecha_respuesta=now() WHERE id_solicitud=? AND estado='PENDIENTE'",text(d,"notes"),id));
            }
            case "POST /admin/prestamos" -> db.value("SELECT fn_registrar_prestamo_directo(?::uuid,?::uuid,?::smallint,now()+(?::integer * interval '1 day'))",
                text(d,"userId"),text(d,"bookId"),text(d,"copy"),text(d,"days"));
            case "PUT /admin/prestamos/devolucion" -> db.value("SELECT fn_registrar_devolucion(?::uuid)",id);
            case "POST /admin/recuperacion" -> {
                require(db.value("SELECT id_usuario FROM usuario WHERE id_usuario=? AND membresia_activa FOR UPDATE",id)!=null,404,"Cuenta no disponible.");
                String token = db.value("SELECT encode(gen_random_bytes(32),'hex')");
                db.update("UPDATE token_recuperacion SET fecha_uso=now() WHERE id_usuario=? AND fecha_uso IS NULL",id);
                db.update("INSERT INTO token_recuperacion(id_usuario,token_hash,fecha_expiracion) VALUES(?,encode(digest(?::text,'sha256'),'hex'),now()+interval '1 hour')",id,token);
                return new Reply(201,Map.of("token",token));
            }
            default -> throw new PortalError(404,"Operación administrativa no encontrada.");
        }
        if (route.startsWith("DELETE ")) return Reply.deleted();
        return create ? Reply.created() : Reply.changed();
    }

    private static void libro(PortalSql db, JsonNode d, boolean create) throws SQLException {
        require(d.path("authorIds").isArray() && !d.path("authorIds").isEmpty() && d.path("genres").isArray(),400,"Selecciona los autores y géneros del libro.");
        String id = opt(d,"id");
        String color = text(d,"color");
        require(color.matches("#[a-fA-F0-9]{6}"),400,"El color de portada no es válido.");
        Object[] values = {text(d,"title"),text(d,"publisher"),text(d,"year"),text(d,"language"),opt(d,"isbn"),opt(d,"description"),color,image(d)};
        if (create) id = db.value("INSERT INTO libro(titulo,editorial,anio_publicacion,idioma,isbn,sinopsis,color,ruta_portada) VALUES(?,?,?,?,?,?,?,?) RETURNING id_libro",values);
        else updated(db.update("UPDATE libro SET titulo=?,editorial=?,anio_publicacion=?,idioma=?,isbn=?,sinopsis=?,color=?,ruta_portada=? WHERE id_libro=?",withId(values,id)));
        // Las participaciones de traducción, ilustración y edición se conservan.
        db.update("DELETE FROM libro_autor WHERE id_libro=? AND id_tipo_participacion=(SELECT id_tipo_participacion FROM tipo_participacion WHERE nombre='AUTOR')",id);
        for (JsonNode a : d.get("authorIds")) db.update("INSERT INTO libro_autor VALUES(?,?,(SELECT id_tipo_participacion FROM tipo_participacion WHERE nombre='AUTOR'))",id,a.asText());
        db.update("DELETE FROM libro_genero WHERE id_libro=?",id);
        for (JsonNode g : d.get("genres")) db.update("INSERT INTO libro_genero VALUES(?,(SELECT id_genero FROM genero WHERE nombre=?))",id,g.asText());
    }

    private static Object[] withId(Object[] fields, String id) {
        Object[] all = java.util.Arrays.copyOf(fields,fields.length+1);
        all[fields.length]=id;
        return all;
    }

    private static String image(JsonNode data) {
        String url=opt(data,"image");
        if (url != null) {
            boolean valid;
            try {
                java.net.URI uri = java.net.URI.create(url);
                valid = ("https".equalsIgnoreCase(uri.getScheme()) && uri.getHost()!=null && uri.getUserInfo()==null)
                    || url.matches("/?images/(?:[a-zA-Z0-9_-]+/)*[a-zA-Z0-9_-]+[.](?i:jpg|jpeg|png|webp|avif|gif)");
            } catch (IllegalArgumentException e) { valid=false; }
            require(valid && url.length()<=300,400,"Usa una URL HTTPS o una ruta images/ de hasta 300 caracteres.");
        }
        return url;
    }

    private static void autor(PortalSql db, JsonNode d, boolean create) throws SQLException {
        String country = opt(d,"country");
        String countryId = db.value("SELECT id_pais FROM pais WHERE nombre=?",country);
        require(country==null || countryId!=null,400,"Selecciona un país válido.");
        Object[] fields={text(d,"name"),text(d,"last"),opt(d,"maternal"),countryId,opt(d,"birth"),opt(d,"death"),opt(d,"bio"),image(d)};
        if (create) db.update("INSERT INTO autor(nombres,apellido_paterno,apellido_materno,id_pais,fecha_nacimiento,fecha_fallecimiento,biografia,ruta_imagen) VALUES(?,?,?,?,?,?,?,?)",fields);
        else updated(db.update("UPDATE autor SET nombres=?,apellido_paterno=?,apellido_materno=?,id_pais=?,fecha_nacimiento=?,fecha_fallecimiento=?,biografia=?,ruta_imagen=? WHERE id_autor=?",withId(fields,text(d,"id"))));
    }

    private static void circulo(PortalSql db, JsonNode d, boolean create) throws SQLException {
        String book=opt(d,"bookId");
        Object[] fields={text(d,"name"),opt(d,"description"),book==null ? text(d,"topic") : null,book,text(d,"day"),text(d,"time"),text(d,"capacity"),text(d,"start"),opt(d,"end")};
        if (create) db.update("INSERT INTO circulo_lectura(nombre,descripcion,tema,id_libro,dia_semana,hora,cupo_maximo,fecha_inicio,fecha_fin) VALUES(?,?,?,?,?,?,?,?,?)",fields);
        else {
            String id=text(d,"id");
            require(db.value("SELECT id_circulo FROM circulo_lectura WHERE id_circulo=? FOR UPDATE",id)!=null,404,"Círculo no encontrado.");
            require(d.path("capacity").asInt()>=Integer.parseInt(db.value("SELECT count(*) FROM inscripcion_circulo WHERE id_circulo=? AND fecha_baja IS NULL",id)),409,"El cupo es menor que el número de inscritos.");
            updated(db.update("UPDATE circulo_lectura SET nombre=?,descripcion=?,tema=?,id_libro=?,dia_semana=?,hora=?,cupo_maximo=?,fecha_inicio=?,fecha_fin=? WHERE id_circulo=?",withId(fields,id)));
        }
    }

    private static void cuenta(PortalSql db, JsonNode d, boolean create,String admin) throws SQLException {
        String role=text(d,"role");
        require(role.equals("Administrador") || role.equals("Usuario"),400,"Rol desconocido.");
        String roleId=db.value("SELECT id_rol FROM rol WHERE nombre=upper(?::text)",role);
        boolean active=d.path("active").asBoolean();
        String id=opt(d,"id");
        require(!admin.equals(id) || (active && role.equals("Administrador")),409,"Conserva el acceso de tu propia cuenta administradora.");
        String password=opt(d,"password");
        if (create) db.update("""
            INSERT INTO usuario(nombres,apellido_paterno,apellido_materno,correo,telefono,id_rol,membresia_activa,contrasena_hash,numero_socio)
            VALUES(?,?,?,?,?,?,?,?,?)
            """,text(d,"name"),text(d,"last"),opt(d,"maternal"),text(d,"email"),opt(d,"phone"),roleId,active,passwordHash(text(d,"password")),opt(d,"member"));
        else updated(db.update("""
            UPDATE usuario SET nombres=?,apellido_paterno=?,apellido_materno=CASE WHEN ? THEN ? ELSE apellido_materno END,correo=?,telefono=?,id_rol=?,membresia_activa=?,
              contrasena_hash=coalesce(?::text,contrasena_hash),numero_socio=? WHERE id_usuario=?
            """,text(d,"name"),text(d,"last"),d.has("maternal"),opt(d,"maternal"),text(d,"email"),opt(d,"phone"),roleId,active,password==null ? null : passwordHash(password),text(d,"member"),id));
    }
}
