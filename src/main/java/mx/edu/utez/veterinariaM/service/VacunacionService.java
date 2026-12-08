package mx.edu.utez.veterinariaM.service;

import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.*;
import mx.edu.utez.veterinariaM.repository.CargoPendienteRepository;
import mx.edu.utez.veterinariaM.repository.ProductoRepository;
import mx.edu.utez.veterinariaM.repository.UsuarioRepository;
import mx.edu.utez.veterinariaM.repository.VacunacionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;

/** 4.4 Registro de vacuna o desparasitación (solo VETERINARIO). Agrega cargo pendiente; NO descuenta inventario. */
@Service
@Transactional
@RequiredArgsConstructor
public class VacunacionService {
    private static final List<CategoriaProducto> CATEGORIAS = List.of(CategoriaProducto.VACUNA, CategoriaProducto.MEDICAMENTO);

    private final VacunacionRepository vacunaciones;
    private final ConsultaService consultas;
    private final ProductoRepository productos;
    private final CargoPendienteRepository cargos;
    private final UsuarioRepository usuarios;

    @Transactional(readOnly = true)
    public List<Producto> productosAplicables() {
        return productos.findByActivoTrueAndCategoriaInOrderByNombre(CATEGORIAS);
    }

    public Vacunacion registrar(VacunaForm f, Long vetId) {
        if (f.getConsultaId() == null) throw new ReglaException("Elige la consulta para registrar la aplicación.");
        Consulta c = consultas.obtener(f.getConsultaId());
        if (!c.getVeterinario().getId().equals(vetId)) {
            throw new ReglaException("Solo el veterinario que atendió esta consulta puede registrar vacunas o desparasitaciones.");
        }
        if (cargos.existsByCitaIdAndEstado(c.getCita().getId(), EstadoCargo.COBRADO)) {
            throw new ReglaException("Esta cita ya fue cobrada; ya no se pueden agregar aplicaciones.");
        }

        String prodTexto = f.getProductoId() == null ? "" : f.getProductoId().trim();
        if (prodTexto.isEmpty()) throw new ReglaException("producto", "Elige el producto del inventario.");
        Long prodId;
        try {
            prodId = Long.parseLong(prodTexto);
        } catch (NumberFormatException e) {
            throw new ReglaException("producto", "El producto elegido no es válido.");
        }
        Producto p = productos.findById(prodId).filter(Producto::isActivo)
                .orElseThrow(() -> new ReglaException("producto", "El producto elegido no está activo."));
        if (!CATEGORIAS.contains(p.getCategoria())) {
            throw new ReglaException("producto", "Solo se pueden aplicar productos de categoría Vacuna o Medicamento.");
        }

        String lote = f.getLote() == null ? "" : f.getLote().trim();
        if (lote.isEmpty()) throw new ReglaException("lote", "Captura el lote.");
        if (lote.length() > 40) throw new ReglaException("lote", "El lote admite hasta 40 caracteres.");

        LocalDate aplicacion = fechaObligatoria(f.getFechaAplicacion(), "fechaAplicacion", "La fecha de aplicación");
        LocalDate proxima = fechaOpcional(f.getProximaDosis(), "proximaDosis");
        if (proxima != null && proxima.isBefore(aplicacion)) {
            throw new ReglaException("proximaDosis", "La fecha de próxima dosis no puede ser anterior a la fecha de aplicación.");
        }

        Usuario vet = usuarios.getReferenceById(vetId);
        LocalDateTime ahora = LocalDateTime.now();

        Vacunacion v = new Vacunacion();
        v.setMascota(c.getMascota());
        v.setConsulta(c);
        v.setProducto(p);
        v.setNombreProducto(p.getNombre());
        v.setLote(lote);
        v.setFechaAplicacion(aplicacion);
        v.setProximaDosis(proxima);
        v.setCreadoPor(vet);
        v.setCreadoEn(ahora);
        vacunaciones.save(v);

        // Se agrega al cobro pendiente; el inventario se descuenta al pagar en Caja, NO aquí
        CargoPendiente cargo = new CargoPendiente();
        cargo.setCita(c.getCita());
        cargo.setMascota(c.getMascota());
        cargo.setProducto(p);
        cargo.setDescripcion(p.getNombre() + " (lote " + lote + ")");
        cargo.setCantidad(1);
        cargo.setPrecioUnitario(p.getPrecioVenta());
        cargo.setAplicaIva(true);
        cargo.setEstado(EstadoCargo.PENDIENTE);
        cargo.setCreadoPor(vet);
        cargo.setCreadoEn(ahora);
        cargos.save(cargo);

        return v;
    }

    private static LocalDate fechaObligatoria(String texto, String campo, String etiqueta) {
        String t = texto == null ? "" : texto.trim();
        if (t.isEmpty()) throw new ReglaException(campo, etiqueta + " es obligatoria.");
        try {
            return LocalDate.parse(t);
        } catch (DateTimeParseException e) {
            throw new ReglaException(campo, etiqueta + " no es válida.");
        }
    }

    private static LocalDate fechaOpcional(String texto, String campo) {
        if (texto == null || texto.isBlank()) return null;
        try {
            return LocalDate.parse(texto.trim());
        } catch (DateTimeParseException e) {
            throw new ReglaException(campo, "La fecha de próxima dosis no es válida.");
        }
    }
}
