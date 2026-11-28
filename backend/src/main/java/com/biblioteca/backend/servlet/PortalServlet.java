package com.biblioteca.backend.servlet;

import com.biblioteca.backend.config.Database;
import com.biblioteca.backend.security.PasswordHash;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.*;
import java.util.Map;
import static com.biblioteca.backend.servlet.PortalError.require;

@WebServlet("/portal/*")
public final class PortalServlet extends HttpServlet {
    record Reply(int status, Object body) {
        static Reply changed() { return new Reply(200, Map.of("ok",true)); }
        static Reply created() { return new Reply(201, Map.of("ok",true)); }
        static Reply deleted() { return new Reply(204,null); }
    }

    record Identity(String user, boolean admin) {
        static Identity from(HttpServletRequest request, PortalSql db) throws SQLException {
            HttpSession session = request.getSession(false);
            if (session != null) {
                String user = (String) session.getAttribute("user");
                String role = db.value("""
                    SELECT nombre FROM usuario JOIN rol USING(id_rol)
                    WHERE id_usuario=? AND membresia_activa AND contrasena_hash=?
                    """, user, session.getAttribute("credential"));
                if (role != null) return new Identity(user,role.equals("ADMINISTRADOR"));
                session.invalidate();
            }
            return new Identity(null,false);
        }
    }

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse res) throws IOException {
        res.setHeader("Cache-Control","no-store");
        String route = req.getMethod() + " " + req.getPathInfo();
        boolean reading = req.getMethod().equals("GET");
        try {
            if (!reading) {
                require("web".equals(req.getHeader("X-Biblioteca")),403,"Solicitud de origen no autorizado.");
                require(req.getContentType()!=null && req.getContentType().startsWith("application/json"),415,"Envía datos JSON.");
            }
            JsonNode data = reading ? PortalSql.JSON.createObjectNode() : ServletJson.readJson(req);
            Reply reply;
            try (Connection connection = Database.getConnection()) {
                if (reading) connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
                connection.setAutoCommit(false);
                try {
                    PortalSql db = new PortalSql(connection);
                    Identity who = Identity.from(req,db);
                    reply = switch (route) {
                        case "GET /biblioteca" -> {
                            PortalLectura.validarDestino(db, who, req.getParameter("scope"), req.getParameter("resource"), req.getParameter("id"));
                            var body = PortalLectura.consultar(db,who.user(),who.admin());
                            body.put("userId",who.user());
                            yield new Reply(200,body);
                        }
                        case "POST /sesion", "POST /registro" -> {
                            boolean register = route.endsWith("/registro");
                            String email = text(data,"email").strip();
                            String password = text(data,"password");
                            String user;
                            if (register) {
                                require(email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"),400,"Introduce un correo válido.");
                                String hash = passwordHash(password);
                                user = db.value("""
                                    INSERT INTO usuario(nombres,apellido_paterno,apellido_materno,correo,telefono,contrasena_hash,id_rol)
                                    VALUES(?,?,?,?,?,?,(SELECT id_rol FROM rol WHERE nombre='USUARIO')) RETURNING id_usuario
                                    """,text(data,"name"),text(data,"last"),opt(data,"maternal"),email,opt(data,"phone"),hash);
                            } else {
                                user = db.value("SELECT id_usuario FROM usuario WHERE correo=?",email);
                            }
                            String hash = db.value("SELECT contrasena_hash FROM usuario WHERE id_usuario=? FOR SHARE",user);
                            require(register || PasswordHash.matches(password,hash),401,"Correo o contraseña incorrectos.");
                            require("t".equals(db.value("SELECT membresia_activa FROM usuario WHERE id_usuario=?",user)),403,"Esta cuenta está inactiva.");
                            connection.commit();
                            HttpSession old = req.getSession(false);
                            if (old != null) old.invalidate();
                            HttpSession session = req.getSession(true);
                            session.setMaxInactiveInterval(1800);
                            session.setAttribute("user",user);
                            session.setAttribute("credential",hash);
                            yield new Reply(register ? 201 : 200,Map.of("ok",true));
                        }
                        case "DELETE /sesion" -> {
                            HttpSession session = req.getSession(false);
                            if (session != null) session.invalidate();
                            yield Reply.deleted();
                        }
                        case "POST /restablecer" -> {
                            String token = text(data,"token");
                            String user = db.value("""
                                UPDATE token_recuperacion SET fecha_uso=now()
                                WHERE token_hash=encode(digest(?::text,'sha256'),'hex') AND fecha_uso IS NULL
                                AND fecha_expiracion>now() RETURNING id_usuario
                                """,token);
                            require(user!=null,400,"El enlace ya se usó, venció o es incorrecto.");
                            db.update("UPDATE usuario SET contrasena_hash=? WHERE id_usuario=?",passwordHash(text(data,"password")),user);
                            yield Reply.changed();
                        }
                        default -> {
                            require(who.user()!=null,401,"Inicia sesión para continuar.");
                            if (req.getPathInfo()!=null && req.getPathInfo().startsWith("/admin/")) {
                                require(who.admin(),403,"Se requiere una cuenta administradora.");
                                yield PortalAdmin.ejecutar(route,data,db,who.user());
                            }
                            yield PortalLector.ejecutar(route,data,db,who);
                        }
                    };
                    connection.commit();
                } catch (Exception e) {
                    connection.rollback();
                    throw e;
                }
            }
            if (reply.status()==204) ServletJson.noContent(res);
            else ServletJson.send(res,reply.status(),reply.body());
        } catch (PortalError e) {
            ServletJson.error(res,e.status,e.getMessage());
        } catch (IllegalArgumentException e) {
            ServletJson.error(res,400,e.getMessage());
        } catch (SQLException e) {
            if ("P0001".equals(e.getSQLState())) {
                String message = e instanceof org.postgresql.util.PSQLException p && p.getServerErrorMessage()!=null
                    ? p.getServerErrorMessage().getMessage() : "La operación no está disponible.";
                ServletJson.error(res,409,message);
            } else if (e.getSQLState()!=null && e.getSQLState().startsWith("08")) {
                ServletJson.error(res,503,"La base de datos no está disponible.");
            } else ServletJson.databaseError(res,e);
        } catch (ExceptionInInitializerError | NoClassDefFoundError e) {
            ServletJson.error(res,503,"La conexión con la base de datos no está disponible.");
        }
    }

    static String text(JsonNode body,String field) {
        String value = opt(body,field);
        require(value!=null,400,"Completa el campo " + field + ".");
        return value;
    }

    static String opt(JsonNode body,String field) {
        JsonNode item = body.path(field);
        return item.isValueNode() && !item.isNull() && !item.asText().isBlank() ? item.asText() : null;
    }

    static String passwordHash(String password) {
        require(password.length()>=8 && password.length()<=256,400,"Usa una contraseña de 8 a 256 caracteres.");
        return PasswordHash.create(password);
    }

    static void updated(int count) {
        require(count==1,404,"El registro ya no está disponible para esta operación.");
    }
}
