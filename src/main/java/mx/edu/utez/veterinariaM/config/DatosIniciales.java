package mx.edu.utez.veterinariaM.config;

import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.Rol;
import mx.edu.utez.veterinariaM.model.Servicio;
import mx.edu.utez.veterinariaM.model.Usuario;
import mx.edu.utez.veterinariaM.repository.ServicioRepository;
import mx.edu.utez.veterinariaM.repository.UsuarioRepository;
import mx.edu.utez.veterinariaM.service.PasswordUtil;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Usuarios y servicios de prueba la primera vez que arranca (base vacía). */
@Component
@RequiredArgsConstructor
public class DatosIniciales implements CommandLineRunner {
    private final UsuarioRepository usuarios;
    private final ServicioRepository servicios;

    @Override
    public void run(String... args) {
        if (usuarios.count() == 0) {
            usuario("Ana", "Torres", "admin@mascotas.com", Rol.ADMIN, "Admin1234");
            usuario("Laura", "Gómez", "recepcion@mascotas.com", Rol.RECEPCIONISTA, "Recepcion1");
            usuario("Carlos", "Ruiz", "vet@mascotas.com", Rol.VETERINARIO, "Veterinario1");
        }
        if (servicios.count() == 0) {
            servicio("Consulta general", 30, "350.00");
            servicio("Vacunación", 15, "250.00");
            servicio("Desparasitación", 15, "180.00");
            servicio("Cirugía", 120, "2500.00");
        }
        // Bases anteriores al catálogo de precios: los servicios sin precio reciben uno para poder editarlo después
        for (Servicio s : servicios.findByPrecioIsNull()) {
            s.setPrecio(new BigDecimal(precioSugerido(s.getNombre())));
            s.setAplicaIva(true);
            servicios.save(s);
        }
    }

    private void usuario(String nombre, String apellidos, String correo, Rol rol, String clave) {
        Usuario u = new Usuario();
        u.setNombre(nombre);
        u.setApellidos(apellidos);
        u.setCorreo(correo);
        u.setTelefono("7770000000");
        u.setRol(rol);
        u.setPasswordHash(PasswordUtil.hash(clave));
        usuarios.save(u);
    }

    private static String precioSugerido(String nombre) {
        return switch (nombre.toLowerCase()) {
            case "consulta general" -> "350.00";
            case "vacunación", "vacunacion" -> "250.00";
            case "desparasitación", "desparasitacion" -> "180.00";
            case "cirugía", "cirugia" -> "2500.00";
            default -> "100.00";
        };
    }

    private void servicio(String nombre, int minutos, String precio) {
        Servicio s = new Servicio();
        s.setNombre(nombre);
        s.setDuracionMin(minutos);
        s.setPrecio(new BigDecimal(precio));
        s.setAplicaIva(true);
        s.setCreadoEn(LocalDateTime.now());
        servicios.save(s);
    }
}
