package com.biblioteca.backend.servlet;

import com.fasterxml.jackson.databind.JsonNode;
import java.sql.SQLException;
import static com.biblioteca.backend.servlet.PortalServlet.*;
import static com.biblioteca.backend.servlet.PortalError.require;

final class PortalLector {
    static Reply ejecutar(String route, JsonNode data, PortalSql db, Identity who) throws SQLException {
        String user = who.user();
        String id = opt(data,"id");
        String book = opt(data,"bookId");
        return switch (route) {
            case "PUT /perfil" -> {
                updated(db.update("UPDATE usuario SET nombres=?,apellido_paterno=?,apellido_materno=CASE WHEN ? THEN ? ELSE apellido_materno END,telefono=? WHERE id_usuario=?",
                    text(data,"name"),text(data,"last"),data.has("maternal"),opt(data,"maternal"),opt(data,"phone"),user));
                yield Reply.changed();
            }
            case "POST /favoritos" -> {
                db.update("INSERT INTO favorito(id_usuario,id_libro) VALUES(?,?)",user,book);
                yield Reply.created();
            }
            case "DELETE /favoritos" -> {
                updated(db.update("DELETE FROM favorito WHERE id_usuario=? AND id_libro=?",user,book));
                yield Reply.deleted();
            }
            case "POST /resenas", "PUT /resenas" -> {
                if (route.startsWith("POST")) {
                    db.update("INSERT INTO resena(id_usuario,id_libro,calificacion,comentario) VALUES(?,?,?::smallint,?)",
                        user,book,text(data,"rating"),opt(data,"comment"));
                    yield Reply.created();
                }
                updated(db.update("UPDATE resena SET calificacion=?::smallint,comentario=?,fecha=now() WHERE id_usuario=? AND id_libro=?",
                    text(data,"rating"),opt(data,"comment"),user,book));
                yield Reply.changed();
            }
            case "DELETE /resenas" -> {
                String owner = text(data,"userId");
                require(who.admin() || user.equals(owner),403,"Solo puedes eliminar tus propias reseñas.");
                updated(db.update("DELETE FROM resena WHERE id_usuario=? AND id_libro=?",owner,book));
                yield Reply.deleted();
            }
            case "POST /solicitudes" -> {
                require(db.value("SELECT id_libro FROM libro WHERE id_libro=? AND activo FOR SHARE",book)!=null,404,"Libro no disponible.");
                db.value("SELECT fn_solicitar_prestamo(?::uuid,?::uuid)",user,book);
                yield Reply.created();
            }
            case "PUT /solicitudes/cancelacion" -> {
                updated(db.update("UPDATE solicitud_prestamo SET estado='CANCELADA',fecha_respuesta=now() WHERE id_solicitud=? AND id_usuario=? AND estado='PENDIENTE'",id,user));
                yield Reply.changed();
            }
            case "PUT /prestamos/renovacion" -> {
                int count = db.update("""
                    UPDATE prestamo SET fecha_limite=fecha_limite+interval '7 days',
                      id_estado_prestamo=(SELECT id_estado_prestamo FROM estado_prestamo WHERE nombre='RENOVADO')
                    WHERE id_prestamo=? AND id_usuario=? AND fecha_devolucion IS NULL AND fecha_limite::date>=current_date
                    AND id_estado_prestamo=(SELECT id_estado_prestamo FROM estado_prestamo WHERE nombre='ACTIVO')
                    """,id,user);
                require(count==1,409,"Este préstamo no admite otra renovación.");
                yield Reply.changed();
            }
            case "POST /inscripciones" -> {
                String circle = text(data,"circleId");
                String capacity = db.value("SELECT cupo_maximo FROM circulo_lectura WHERE id_circulo=? AND activo FOR UPDATE",circle);
                require(capacity!=null,404,"El círculo no está disponible.");
                int used = Integer.parseInt(db.value("SELECT count(*) FROM inscripcion_circulo WHERE id_circulo=? AND fecha_baja IS NULL",circle));
                require(used<Integer.parseInt(capacity),409,"El círculo ya está lleno.");
                db.update("INSERT INTO inscripcion_circulo(id_usuario,id_circulo,confirmada) VALUES(?,?,false)",user,circle);
                yield Reply.created();
            }
            case "PUT /inscripciones/cancelacion" -> {
                updated(db.update("UPDATE inscripcion_circulo SET fecha_baja=now() WHERE id_inscripcion=? AND (id_usuario=? OR ?) AND fecha_baja IS NULL",id,user,who.admin()));
                yield Reply.changed();
            }
            default -> throw new PortalError(404,"Operación no encontrada.");
        };
    }
}
