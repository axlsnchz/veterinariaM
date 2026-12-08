package mx.edu.utez.veterinariaM.service;

import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.Cliente;
import mx.edu.utez.veterinariaM.model.Mascota;
import mx.edu.utez.veterinariaM.repository.ClienteRepository;
import mx.edu.utez.veterinariaM.repository.MascotaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static mx.edu.utez.veterinariaM.service.UsuarioService.vacio;

@Service
@RequiredArgsConstructor
public class ClienteService {
    private static final Pattern ID_MASCOTA = Pattern.compile("(?i)^(MAS-)?0*(\\d{1,9})$");

    private final ClienteRepository clientes;
    private final MascotaRepository mascotas;
    private final UsuarioService usuarios;

    // ---------- 2.3 Consultar (nombre, teléfono o ID de mascota) ----------
    public Page<Cliente> buscar(String q, int pagina) {
        String texto = q == null ? "" : q.trim();
        Matcher m = ID_MASCOTA.matcher(texto);
        Long idMascota = m.matches() ? Long.valueOf(m.group(2)) : null;
        return clientes.buscar(texto, idMascota, PageRequest.of(Math.max(pagina, 0), 10, Sort.by("nombre")));
    }

    public Cliente obtener(Long id) {
        return clientes.findById(id).orElseThrow(() -> new ReglaException("No encontramos ese cliente."));
    }

    public Cliente porUsuario(Long usuarioId) {
        return clientes.findByUsuarioId(usuarioId).orElseThrow(() -> new ReglaException("Tu cuenta no está ligada a un cliente."));
    }

    // ---------- 2.1 y 2.4 Registrar / actualizar cliente ----------
    @Transactional
    public Cliente guardar(Cliente datos) {
        UsuarioService.validarPersona(datos.getNombre(), datos.getApellidos(), datos.getTelefono());
        Long id = datos.getId();
        boolean telefonoRepetido = id == null
                ? clientes.existsByTelefono(datos.getTelefono())
                : clientes.existsByTelefonoAndIdNot(datos.getTelefono(), id);
        if (telefonoRepetido) throw new ReglaException("telefono", "Ese teléfono ya pertenece a otro cliente. Búscalo en la lista.");

        Cliente c = id == null ? new Cliente() : obtener(id);
        // Si captura correo y aún no tiene acceso, se crea su cuenta del portal
        boolean darAcceso = c.getUsuario() == null && !vacio(datos.getCorreo());
        if (darAcceso) c.setCorreo(usuarios.validarCorreoNuevo(datos.getCorreo()));

        c.setNombre(datos.getNombre().trim());
        c.setApellidos(datos.getApellidos().trim());
        c.setTelefono(datos.getTelefono());
        c.setDireccion(datos.getDireccion());
        c.setAceptaWhatsapp(datos.isAceptaWhatsapp());
        clientes.save(c);
        if (darAcceso) c.setUsuario(usuarios.crearAccesoCliente(c));
        return c;
    }

    @Transactional
    public Cliente cambiarEstado(Long id) {
        Cliente c = obtener(id);
        c.setActivo(!c.isActivo());
        if (c.getUsuario() != null) c.getUsuario().setActivo(c.isActivo());
        return c;
    }

    // ---------- 2.2 y 2.4 Mascotas ----------
    public Mascota mascota(Long id) {
        return mascotas.findById(id).orElseThrow(() -> new ReglaException("No encontramos esa mascota."));
    }

    public List<Mascota> mascotasActivas() {
        return mascotas.findByActivoTrueAndClienteActivoTrueOrderByNombre();
    }

    @Transactional
    public Mascota guardarMascota(Mascota datos, Long clienteId, MultipartFile archivo) {
        Cliente dueno = obtener(clienteId);
        if (!dueno.isActivo()) throw new ReglaException("El cliente está inactivo. Reactívalo antes de agregar mascotas.");
        if (vacio(datos.getNombre())) throw new ReglaException("nombre", "Escribe el nombre de la mascota.");
        if (datos.getEspecie() == null) throw new ReglaException("especie", "Elige la especie.");
        if (vacio(datos.getSexo())) throw new ReglaException("sexo", "Indica si es macho o hembra.");
        if (datos.getFechaNacimiento() != null && datos.getFechaNacimiento().isAfter(LocalDate.now())) {
            throw new ReglaException("fechaNacimiento", "La fecha de nacimiento no puede ser futura.");
        }

        Mascota m = datos.getId() == null ? new Mascota() : mascota(datos.getId());
        if (m.getId() == null) m.setCliente(dueno); // 1 dueño por mascota
        m.setNombre(datos.getNombre().trim());
        m.setEspecie(datos.getEspecie());
        m.setRaza(datos.getRaza());
        m.setSexo(datos.getSexo());
        m.setFechaNacimiento(datos.getFechaNacimiento());
        m.setSenas(datos.getSenas());
        m.setEsterilizado(datos.isEsterilizado());

        if (archivo != null && !archivo.isEmpty()) {
            String tipo = archivo.getContentType();
            if (!"image/jpeg".equals(tipo) && !"image/png".equals(tipo)) throw new ReglaException("foto", "La foto debe ser JPG o PNG.");
            if (archivo.getSize() > 2 * 1024 * 1024) throw new ReglaException("foto", "La foto pesa más de 2 MB. Elige una más ligera.");
            try {
                m.setFoto(archivo.getBytes());
                m.setFotoTipo(tipo);
            } catch (IOException e) {
                throw new ReglaException("foto", "No pudimos leer la foto. Intenta con otra.");
            }
        }
        return mascotas.save(m);
    }

    /** Baja lógica (por ejemplo, si falleció) o reactivación. */
    @Transactional
    public Mascota cambiarEstadoMascota(Long id, LocalDate fechaBaja) {
        Mascota m = mascota(id);
        if (m.isActivo()) {
            if (fechaBaja != null && fechaBaja.isAfter(LocalDate.now())) throw new ReglaException("La fecha de baja no puede ser futura.");
            m.setActivo(false);
            m.setFechaBaja(fechaBaja == null ? LocalDate.now() : fechaBaja);
        } else {
            m.setActivo(true);
            m.setFechaBaja(null);
        }
        return m;
    }
}
