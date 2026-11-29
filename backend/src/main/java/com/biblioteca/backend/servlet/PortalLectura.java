package com.biblioteca.backend.servlet;

import java.sql.SQLException;
import java.util.*;

final class PortalLectura {
    static void validarDestino(PortalSql db, PortalServlet.Identity who, String scope, String resource, String id) throws SQLException {
        if ("admin".equals(scope) || "cuenta".equals(scope)) {
            PortalError.require(who.user()!=null,401,"Inicia sesión para consultar esta página.");
            PortalError.require(!"admin".equals(scope) || who.admin(),403,"Se requiere una cuenta administradora.");
        }
        if (resource==null) return;
        String sql = switch (resource) {
            case "libros" -> "SELECT id_libro FROM libro WHERE id_libro=? AND (activo OR ?)";
            case "autores" -> "SELECT id_autor FROM autor WHERE id_autor=? AND (activo OR ?)";
            case "circulos" -> "SELECT id_circulo FROM circulo_lectura WHERE id_circulo=? AND (activo OR ?)";
            case "usuarios" -> "SELECT id_usuario FROM usuario WHERE id_usuario=? AND ?";
            default -> throw new PortalError(404,"Recurso no encontrado.");
        };
        try { java.util.UUID.fromString(id); }
        catch (IllegalArgumentException | NullPointerException e) { throw new PortalError(404,"Identificador no encontrado."); }
        PortalError.require(db.value(sql,id,who.admin())!=null,404,"El registro solicitado no existe.");
    }

    static Map<String, Object> consultar(PortalSql db, String user, boolean admin) throws SQLException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("books", db.list("""
            SELECT id_libro id, titulo title, coalesce(isbn,'') isbn, editorial publisher, idioma language,
                   anio_publicacion AS "year", coalesce(sinopsis,'') description, color, activo active, coalesce(ruta_portada,'') image,
                   array(SELECT DISTINCT id_autor FROM libro_autor JOIN tipo_participacion USING(id_tipo_participacion) WHERE nombre='AUTOR' AND id_libro=l.id_libro ORDER BY id_autor) "authorIds",
                   array(SELECT nombre FROM libro_genero JOIN genero USING(id_genero) WHERE id_libro=l.id_libro ORDER BY nombre) genres
            FROM libro l ORDER BY titulo, id_libro
            """));
        data.put("authors", db.list("""
            SELECT id_autor id, nombres name, apellido_paterno AS "last", coalesce(apellido_materno,'') maternal,
                   coalesce(p.nombre,'') country, coalesce(fecha_nacimiento::text,'') birth,
                   coalesce(fecha_fallecimiento::text,'') death, coalesce(biografia,'') bio, activo active, coalesce(ruta_imagen,'') image
            FROM autor LEFT JOIN pais p USING(id_pais) ORDER BY apellido_paterno,nombres
            """));
        data.put("countries", db.list("SELECT id_pais id, codigo_iso code, nombre name FROM pais ORDER BY nombre"));
        data.put("genres", db.list("SELECT id_genero id, nombre name FROM genero ORDER BY nombre"));
        data.put("conditions", db.list("SELECT id_condicion_ejemplar id, nombre name, permite_prestamo lendable FROM condicion_ejemplar ORDER BY id_condicion_ejemplar"));
        data.put("roles",admin ? db.list("SELECT id_rol id,nombre name FROM rol ORDER BY id_rol") : List.of());
        data.put("loanStates",admin ? db.list("SELECT id_estado_prestamo id,nombre name FROM estado_prestamo ORDER BY id_estado_prestamo") : List.of());
        data.put("participations",admin ? db.list("SELECT id_tipo_participacion id,nombre name FROM tipo_participacion ORDER BY nombre") : List.of());
        data.put("credits",admin ? db.list("""
            SELECT id_libro "bookId",id_autor "authorId",id_tipo_participacion "typeId"
            FROM libro_autor ORDER BY id_libro,id_autor,id_tipo_participacion
            """) : List.of());
        data.put("copies", db.list("""
            SELECT id_libro "bookId", num_ejemplar number,
                   CASE WHEN ? THEN coalesce(codigo_inventario,'') ELSE '' END code,
                   coalesce(ubicacion,'') location, ce.nombre AS "condition", ce.permite_prestamo lendable,
                   EXISTS (SELECT FROM prestamo p WHERE p.id_libro=e.id_libro AND p.num_ejemplar=e.num_ejemplar AND fecha_devolucion IS NULL) lent
            FROM ejemplar e JOIN condicion_ejemplar ce USING(id_condicion_ejemplar) ORDER BY id_libro,num_ejemplar
            """, admin));
        data.put("reviews", db.list("""
            SELECT concat(id_usuario,'/',id_libro) id, id_usuario "userId", id_libro "bookId",
                   calificacion rating, coalesce(comentario,'') comment, fecha::date AS "date", concat_ws(' ',nombres,apellido_paterno,apellido_materno) reviewer
            FROM resena JOIN usuario USING(id_usuario) ORDER BY fecha DESC
            """));
        data.put("circles", db.list("""
            SELECT id_circulo id, nombre name, coalesce(descripcion,'') description, coalesce(tema,'') topic,
                   dia_semana AS "day", to_char(hora,'HH24:MI') AS "time", cupo_maximo capacity, fecha_inicio AS "start",
                   coalesce(fecha_fin::text,'') "end", id_libro "bookId", activo active,
                   (SELECT count(*) FROM inscripcion_circulo e WHERE e.id_circulo=c.id_circulo AND fecha_baja IS NULL
                     AND NOT (? OR e.id_usuario IS NOT DISTINCT FROM ?::uuid)) "enrolledBase"
            FROM circulo_lectura c ORDER BY fecha_inicio,nombre
            """, admin,user));
        data.put("accounts", db.list("""
            SELECT id_usuario id, numero_socio member,nombres name,apellido_paterno AS "last",coalesce(apellido_materno,'') maternal,
                   correo email,coalesce(telefono,'') phone,initcap(r.nombre) role,membresia_activa active,fecha_registro::date joined
            FROM usuario JOIN rol r USING(id_rol) WHERE ? OR id_usuario=? ORDER BY nombres,apellido_paterno
            """,admin,user));
        data.put("requests", db.list("""
            SELECT id_solicitud id,id_usuario "userId",id_libro "bookId",fecha_solicitud::date AS "date",
                   CASE WHEN estado='ATENDIDA' THEN 'Aprobada' ELSE initcap(estado) END status,
                   coalesce(fecha_respuesta::date::text,'') answered,coalesce(observaciones,'') notes
            FROM solicitud_prestamo WHERE ? OR id_usuario=? ORDER BY fecha_solicitud DESC
            """,admin,user));
        data.put("loans", db.list("""
            SELECT id_prestamo id,id_usuario "userId",id_libro "bookId",num_ejemplar copy,fecha_prestamo::date AS "date",
                   (id_estado_prestamo=(SELECT id_estado_prestamo FROM estado_prestamo WHERE nombre='ACTIVO')) renewable, fecha_limite::date due,coalesce(fecha_devolucion::date::text,'') returned,id_solicitud "requestId"
            FROM prestamo WHERE ? OR id_usuario=? ORDER BY fecha_prestamo DESC
            """,admin,user));
        data.put("enrollments", db.list("""
            SELECT id_inscripcion id,id_usuario "userId",id_circulo "circleId",fecha_inscripcion::date AS "date",
                   CASE WHEN fecha_baja IS NOT NULL THEN 'Cancelada' WHEN confirmada THEN 'Activa' ELSE 'Pendiente' END status
            FROM inscripcion_circulo WHERE ? OR id_usuario=? ORDER BY fecha_inscripcion DESC
            """,admin,user));
        data.put("favorites",user == null ? Map.of() : Map.of(user, db.list("SELECT id_libro id FROM favorito WHERE id_usuario=?",user)
                .stream().map(row -> row.get("id").asText()).toList()));
        return data;
    }
}
