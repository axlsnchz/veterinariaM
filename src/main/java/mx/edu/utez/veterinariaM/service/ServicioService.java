package mx.edu.utez.veterinariaM.service;

import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.Servicio;
import mx.edu.utez.veterinariaM.model.ServicioForm;
import mx.edu.utez.veterinariaM.repository.ServicioRepository;
import mx.edu.utez.veterinariaM.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** 5.3 Catálogo de servicios (solo ADMIN). */
@Service
@Transactional
@RequiredArgsConstructor
public class ServicioService {
    private static final int MIN_DURACION = 5;
    private static final int MAX_DURACION = 480;

    private final ServicioRepository repo;
    private final UsuarioRepository usuarios;

    @Transactional(readOnly = true)
    public List<Servicio> listar() {
        return repo.findAllByOrderByNombre();
    }

    @Transactional(readOnly = true)
    public Servicio obtener(Long id) {
        return repo.findById(id).orElseThrow(() -> new ReglaException("Ese servicio no existe."));
    }

    public Servicio guardar(ServicioForm f, Long usuarioId) {
        String nombre = f.getNombre() == null ? "" : f.getNombre().trim().replaceAll("\\s+", " ");
        if (nombre.isEmpty()) throw new ReglaException("nombre", "Escribe el nombre del servicio.");
        if (nombre.length() < 3 || nombre.length() > 80)
            throw new ReglaException("nombre", "El nombre debe tener entre 3 y 80 caracteres.");
        for (Servicio otro : repo.findByNombreIgnoreCase(nombre)) {
            if (!otro.getId().equals(f.getId())) {
                throw new ReglaException("nombre", "Ya existe un servicio llamado «" + otro.getNombre() + "»"
                        + (otro.isActivo() ? "." : ". Está dado de baja: reactívalo desde la lista."));
            }
        }
        int duracion = entero(f.getDuracionMin());
        if (duracion < MIN_DURACION || duracion > MAX_DURACION)
            throw new ReglaException("duracionMin", "La duración debe estar entre " + MIN_DURACION + " y " + MAX_DURACION + " minutos.");
        BigDecimal precio = precio(f.getPrecio());

        Servicio s;
        if (f.getId() == null) {
            s = new Servicio();
            s.setCreadoPor(usuarios.getReferenceById(usuarioId));
            s.setCreadoEn(LocalDateTime.now());
        } else {
            s = obtener(f.getId());
            s.setModificadoPor(usuarios.getReferenceById(usuarioId));
            s.setModificadoEn(LocalDateTime.now());
        }
        s.setNombre(nombre);
        s.setDuracionMin(duracion);
        s.setPrecio(precio);
        s.setAplicaIva(f.isAplicaIva());
        return repo.save(s);
    }

    /** Baja lógica (o reactivación). Nunca se borra el registro. */
    public Servicio cambiarEstado(Long id, Long usuarioId) {
        Servicio s = obtener(id);
        s.setActivo(!s.isActivo());
        s.setModificadoPor(usuarios.getReferenceById(usuarioId));
        s.setModificadoEn(LocalDateTime.now());
        return repo.save(s);
    }

    private int entero(String texto) {
        String t = texto == null ? "" : texto.trim();
        if (t.isEmpty()) throw new ReglaException("duracionMin", "Captura la duración en minutos.");
        if (!t.matches("-?\\d{1,6}")) throw new ReglaException("duracionMin", "La duración debe ser un número entero de minutos.");
        return Integer.parseInt(t);
    }

    private BigDecimal precio(String texto) {
        String t = texto == null ? "" : texto.trim();
        if (t.isEmpty()) throw new ReglaException("precio", "Captura el precio.");
        if (!t.matches("\\d{1,8}(\\.\\d{1,2})?"))
            throw new ReglaException("precio", "El precio debe ser un número positivo con máximo 2 decimales, ej. 350.50.");
        BigDecimal p = new BigDecimal(t);
        if (p.signum() <= 0) throw new ReglaException("precio", "El precio debe ser mayor a 0.");
        return p.setScale(2);
    }
}