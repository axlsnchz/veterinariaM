package mx.edu.utez.veterinariaM.service;

import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.Cliente;
import mx.edu.utez.veterinariaM.model.Rol;
import mx.edu.utez.veterinariaM.model.Usuario;
import mx.edu.utez.veterinariaM.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UsuarioService {
    private static final int MAX_INTENTOS = 5;

    private final UsuarioRepository repo;
    private final NotificacionService notificacion;

    @Value("${app.url}")
    private String appUrl;

    // ---------- 1.1 Inicio de sesión ----------
    public Usuario login(String correo, String clave) {
        Usuario u = repo.findByCorreoIgnoreCase(correo == null ? "" : correo.trim()).orElse(null);
        String generico = "Correo o contraseña incorrectos.";
        if (u == null) throw new ReglaException(generico);

        if (u.getBloqueadoHasta() != null && u.getBloqueadoHasta().isAfter(LocalDateTime.now())) {
            throw new ReglaException("Tu cuenta está bloqueada por varios intentos fallidos. Intenta de nuevo después de las "
                    + u.getBloqueadoHasta().format(DateTimeFormatter.ofPattern("HH:mm")) + ".");
        }
        if (!PasswordUtil.coincide(clave, u.getPasswordHash())) {
            u.setIntentosFallidos(u.getIntentosFallidos() + 1);
            if (u.getIntentosFallidos() >= MAX_INTENTOS) {
                u.setIntentosFallidos(0);
                u.setBloqueadoHasta(LocalDateTime.now().plusMinutes(15));
                repo.save(u);
                throw new ReglaException("Bloqueamos tu cuenta 15 minutos por 5 intentos fallidos. Si no recuerdas tu contraseña, restablécela.");
            }
            repo.save(u);
            throw new ReglaException(generico + " Te quedan " + (MAX_INTENTOS - u.getIntentosFallidos()) + " intentos.");
        }
        if (!u.isActivo()) throw new ReglaException("Tu cuenta está deshabilitada. Comunícate con la clínica.");

        u.setIntentosFallidos(0);
        u.setBloqueadoHasta(null);
        return repo.save(u);
    }

    // ---------- 1.3 Enlaces de contraseña (30 min, un solo uso) ----------
    public void enviarEnlace(Usuario u, String asunto) {
        u.setToken(UUID.randomUUID().toString());
        u.setTokenExpira(LocalDateTime.now().plusMinutes(30));
        repo.save(u);
        notificacion.correo(u.getCorreo(), asunto, appUrl + "/restablecer?token=" + u.getToken());
    }

    public void solicitarRestablecer(String correo) {
        repo.findByCorreoIgnoreCase(correo == null ? "" : correo.trim())
                .filter(Usuario::isActivo)
                .ifPresent(u -> enviarEnlace(u, "Restablece tu contraseña"));
    }

    public Usuario validarToken(String token) {
        if (vacio(token)) throw new ReglaException("Este enlace no es válido. Solicita uno nuevo.");
        Usuario u = repo.findByToken(token)
                .orElseThrow(() -> new ReglaException("Este enlace no es válido o ya se usó. Solicita uno nuevo."));
        if (u.getTokenExpira().isBefore(LocalDateTime.now())) {
            throw new ReglaException("Este enlace expiró (dura 30 minutos). Solicita uno nuevo.");
        }
        return u;
    }

    public void restablecer(String token, String clave, String confirmacion) {
        Usuario u = validarToken(token);
        if (!PasswordUtil.esSegura(clave)) throw new ReglaException("clave", "Usa al menos 8 caracteres, una mayúscula y un número.");
        if (!clave.equals(confirmacion)) throw new ReglaException("confirmacion", "Las contraseñas no coinciden.");
        u.setPasswordHash(PasswordUtil.hash(clave));
        u.setToken(null);
        u.setTokenExpira(null);
        u.setIntentosFallidos(0);
        u.setBloqueadoHasta(null);
        repo.save(u);
    }

    // ---------- 1.4 - 1.6 Usuarios del personal ----------
    public Page<Usuario> buscar(String q, Rol rol, Boolean activo, int pagina) {
        return repo.buscar(q == null ? "" : q.trim(), rol, activo, PageRequest.of(Math.max(pagina, 0), 10, Sort.by("nombre")));
    }

    public Usuario obtener(Long id) {
        return repo.findById(id).orElseThrow(() -> new ReglaException("No encontramos ese usuario."));
    }

    public List<Usuario> veterinarios() {
        return repo.findByRolAndActivoTrueOrderByNombre(Rol.VETERINARIO);
    }

    public Usuario guardar(Usuario datos) {
        validarPersona(datos.getNombre(), datos.getApellidos(), datos.getTelefono());
        if (datos.getRol() == null || datos.getRol() == Rol.CLIENTE) throw new ReglaException("rol", "Elige el rol del personal.");

        boolean nuevo = datos.getId() == null;
        Usuario u;
        if (nuevo) {
            u = new Usuario();
            u.setCorreo(validarCorreoNuevo(datos.getCorreo()));
        } else {
            u = obtener(datos.getId()); // el correo no se edita
        }
        u.setNombre(datos.getNombre().trim());
        u.setApellidos(datos.getApellidos().trim());
        u.setTelefono(datos.getTelefono());
        u.setRol(datos.getRol());
        u.setCedulaProfesional(validarCedula(datos.getRol(), datos.getCedulaProfesional()));
        repo.save(u);
        if (nuevo) enviarEnlace(u, "Crea tu contraseña");
        return u;
    }

    /** La cédula solo aplica a veterinarios y es opcional aquí (se exige al emitir una receta); si se escribe, 7 u 8 dígitos. */
    private String validarCedula(Rol rol, String cedula) {
        if (rol != Rol.VETERINARIO || vacio(cedula)) return null;
        String c = cedula.trim();
        if (!c.matches("\\d{7,8}")) {
            throw new ReglaException("cedulaProfesional", "La cédula profesional debe tener 7 u 8 dígitos, sin espacios.");
        }
        return c;
    }

    public Usuario cambiarEstado(Long id, Long miId) {
        if (id.equals(miId)) throw new ReglaException("No puedes deshabilitar tu propia cuenta.");
        Usuario u = obtener(id);
        u.setActivo(!u.isActivo());
        return repo.save(u);
    }

    /** Acceso al portal para un cliente que dio su correo. */
    public Usuario crearAccesoCliente(Cliente c) {
        Usuario u = new Usuario();
        u.setCorreo(validarCorreoNuevo(c.getCorreo()));
        u.setNombre(c.getNombre());
        u.setApellidos(c.getApellidos());
        u.setTelefono(c.getTelefono());
        u.setRol(Rol.CLIENTE);
        repo.save(u);
        enviarEnlace(u, "Activa tu acceso al portal de la clínica");
        return u;
    }

    public String validarCorreoNuevo(String correo) {
        String c = correo == null ? "" : correo.trim().toLowerCase();
        if (!c.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new ReglaException("correo", "Escribe un correo válido, por ejemplo nombre@correo.com.");
        }
        if (repo.existsByCorreoIgnoreCase(c)) throw new ReglaException("correo", "Ese correo ya está registrado.");
        return c;
    }

    public static void validarPersona(String nombre, String apellidos, String telefono) {
        if (vacio(nombre)) throw new ReglaException("nombre", "Escribe el nombre.");
        if (vacio(apellidos)) throw new ReglaException("apellidos", "Escribe los apellidos.");
        if (telefono == null || !telefono.matches("\\d{10}")) {
            throw new ReglaException("telefono", "El teléfono debe tener 10 dígitos, sin espacios ni guiones.");
        }
    }

    public static boolean vacio(String s) {
        return s == null || s.isBlank();
    }
}
