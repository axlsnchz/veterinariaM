package mx.edu.utez.veterinariaM.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import mx.edu.utez.veterinariaM.model.Rol;
import mx.edu.utez.veterinariaM.model.SesionUsuario;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/** Revisa que haya sesión y que el rol pueda entrar a la ruta (RBAC). */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws Exception {
        // Sin caché: después de cerrar sesión, el botón Atrás no muestra páginas privadas
        res.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
        res.setHeader("Pragma", "no-cache");
        res.setDateHeader("Expires", 0);

        HttpSession sesion = req.getSession(false);
        SesionUsuario yo = sesion == null ? null : (SesionUsuario) sesion.getAttribute("yo");
        if (yo == null) {
            boolean termino = req.getRequestedSessionId() != null && !req.isRequestedSessionIdValid();
            res.sendRedirect(req.getContextPath() + "/login" + (termino ? "?expirada" : ""));
        return false;
        }
        String ruta = req.getRequestURI().substring(req.getContextPath().length());
        if (!permitido(yo.getRol(), ruta, req.getMethod())) {
            res.sendError(HttpServletResponse.SC_FORBIDDEN);
        return false;
        }
        return true;
    }

    static boolean permitido(Rol rol, String ruta, String metodo) {
        if (ruta.equals("/")) return true;
        if (ruta.startsWith("/usuarios")) return rol == Rol.ADMIN;
        if (ruta.startsWith("/portal")) return rol == Rol.CLIENTE;
        if (ruta.startsWith("/clientes") || ruta.startsWith("/mascotas")) {
            if (rol == Rol.RECEPCIONISTA) return true;
            // El veterinario solo consulta
            return rol == Rol.VETERINARIO && metodo.equals("GET") && !ruta.contains("/nuev") && !ruta.contains("/editar");
        }
        if (ruta.startsWith("/citas")) {
            if (rol == Rol.RECEPCIONISTA) return true;
            // El veterinario ve su agenda y pasa pacientes a consulta / atendida
            return rol == Rol.VETERINARIO && (ruta.equals("/citas") || ruta.matches("/citas/\\d+/estado") || (metodo.equals("GET") && ruta.equals("/citas/nueva")) || (metodo.equals("POST") && ruta.equals("/citas/guardar")));
        }
        if (ruta.startsWith("/servicios")) return rol == Rol.ADMIN;
        if (ruta.startsWith("/inventario")) {
            // Alta, edición y baja de productos: solo ADMIN
            if (ruta.startsWith("/inventario/productos")) return rol == Rol.ADMIN;
            // Entradas de mercancía: ADMIN y RECEPCIONISTA
            if (ruta.startsWith("/inventario/entrada")) return rol == Rol.ADMIN || rol == Rol.RECEPCIONISTA;
            // Consulta y historial (solo GET): los tres roles del personal
            boolean consulta = metodo.equals("GET") && (ruta.equals("/inventario") || ruta.matches("/inventario/\\d+/movimientos"));
            return consulta && rol != Rol.CLIENTE;
        }
        if (ruta.startsWith("/expediente")) {
            // RECEPCIONISTA solo consulta datos generales y cartilla (filtrado en ExpedienteService); VETERINARIO ve todo
            return metodo.equals("GET") && ruta.matches("/expediente/\\d+")
                    && (rol == Rol.VETERINARIO || rol == Rol.RECEPCIONISTA);
        }
        if (ruta.startsWith("/consultas") || ruta.startsWith("/recetas") || ruta.startsWith("/vacunas")) {
            // Consultas, recetas (incluido PDF) y vacunas: solo VETERINARIO
            return rol == Rol.VETERINARIO;
        }
        if (ruta.startsWith("/caja")) {
            if (rol != Rol.RECEPCIONISTA && rol != Rol.ADMIN) return false;
            // Cancelar ticket y ver cortes históricos: solo ADMIN
            if (ruta.matches("/caja/tickets/\\d+/cancelar")) return rol == Rol.ADMIN;
            if (ruta.equals("/caja/cortes")) return rol == Rol.ADMIN;
            // Cobrar y registrar corte del día: solo RECEPCIONISTA
            if (ruta.startsWith("/caja/cobrar") || ruta.equals("/caja/corte")) return rol == Rol.RECEPCIONISTA;
            // Resumen/ventas, ver ticket, PDF de ticket y PDF de corte: RECEPCIONISTA y ADMIN
            return metodo.equals("GET");
        }
        if (ruta.startsWith("/recordatorios")) {
            // 7.2 Seguimiento telefónico: solo RECEPCIONISTA
            if (ruta.equals("/recordatorios/seguimiento") || ruta.matches("/recordatorios/\\d+/llamada")) {
                return rol == Rol.RECEPCIONISTA;
            }
            // 7.1 Panel de recordatorios, ejecución manual y simulación: solo ADMIN
            return rol == Rol.ADMIN;
        }
        if (ruta.startsWith("/reportes")) {
            // Módulo 8: Reportes de ventas y citas: solo ADMIN
            return rol == Rol.ADMIN;
        }
        return false;
    }
}