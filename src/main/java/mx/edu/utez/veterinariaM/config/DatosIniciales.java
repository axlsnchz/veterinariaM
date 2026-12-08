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
            servicio("Consulta general", 30);
            servicio("Vacunación", 15);
            servicio("Desparasitación", 15);
            servicio("Cirugía", 120);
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

    private void servicio(String nombre, int minutos) {
        Servicio s = new Servicio();
        s.setNombre(nombre);
        s.setDuracionMin(minutos);
        servicios.save(s);
    }
}
