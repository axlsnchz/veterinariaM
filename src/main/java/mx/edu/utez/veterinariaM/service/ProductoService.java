package mx.edu.utez.veterinariaM.service;

import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.*;
import mx.edu.utez.veterinariaM.repository.MovimientoInventarioRepository;
import mx.edu.utez.veterinariaM.repository.ProductoRepository;
import mx.edu.utez.veterinariaM.repository.UsuarioRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/** Módulo 6: productos, entradas, salidas y alertas de inventario. */
@Service
@Transactional
@RequiredArgsConstructor
public class ProductoService {
    public static final int POR_PAGINA = 10;
    private static final int MAX_CANTIDAD = 100_000;
    private static final int MAX_EXISTENCIA = 10_000_000;
    private static final Pattern SKU = Pattern.compile("[A-Z0-9][A-Z0-9._-]{2,29}");

    private final ProductoRepository productos;
    private final MovimientoInventarioRepository movimientos;
    private final UsuarioRepository usuarios;

    /**
     * Resultado de descontar existencia. Caja (5.2) debe disparar la alerta cuando {@code alertaBajoStock}
     * es true (la existencia quedó en o por debajo del stock mínimo).
     */
    public record ResultadoSalida(Producto producto, int existenciaRestante, boolean alertaBajoStock) {
    }

    // ---------- 6.3 Consulta y alertas ----------

    @Transactional(readOnly = true)
    public Page<Producto> buscar(String q, CategoriaProducto categoria, boolean soloBajo, Boolean activo, int pagina) {
        String texto = q == null ? "" : q.trim();
        return productos.buscar(texto, categoria, soloBajo, activo,
                PageRequest.of(Math.max(pagina, 0), POR_PAGINA, Sort.by("nombre").and(Sort.by("id"))));
    }

    /** Productos activos con existencia <= stock mínimo (insignia del menú). */
    @Transactional(readOnly = true)
    public long contarBajoStock() {
        return productos.contarBajoStock();
    }

    @Transactional(readOnly = true)
    public Producto obtener(Long id) {
        return productos.findById(id).orElseThrow(() -> new ReglaException("Ese producto no existe."));
    }

    @Transactional(readOnly = true)
    public List<Producto> activos() {
        return productos.findByActivoTrueOrderByNombre();
    }

    @Transactional(readOnly = true)
    public Page<MovimientoInventario> historial(Long productoId, int pagina) {
        return movimientos.findByProductoIdOrderByFechaDescIdDesc(productoId,
                PageRequest.of(Math.max(pagina, 0), POR_PAGINA));
    }

    // ---------- 6.1 Registrar / editar producto (ADMIN) ----------

    public Producto guardar(ProductoForm f, Long usuarioId) {
        String nombre = limpiar(f.getNombre());
        if (nombre.isEmpty()) throw new ReglaException("nombre", "Escribe el nombre del producto.");
        if (nombre.length() < 2 || nombre.length() > 100)
            throw new ReglaException("nombre", "El nombre debe tener entre 2 y 100 caracteres.");

        String textoCategoria = limpiar(f.getCategoria());
        if (textoCategoria.isEmpty()) throw new ReglaException("categoria", "Elige la categoría.");
        CategoriaProducto categoria;
        try {
            categoria = CategoriaProducto.valueOf(textoCategoria);
        } catch (IllegalArgumentException e) {
            throw new ReglaException("categoria", "La categoría elegida no es válida.");
        }

        String codigo = limpiar(f.getCodigo()).toUpperCase(Locale.ROOT);
        if (codigo.isEmpty()) throw new ReglaException("codigo", "Escribe el código o SKU.");
        if (!SKU.matcher(codigo).matches())
            throw new ReglaException("codigo", "El código debe tener de 3 a 30 caracteres: letras, números, punto, guion o guion bajo, sin espacios.");
        Optional<Producto> repetido = productos.findByCodigoIgnoreCase(codigo);
        if (repetido.isPresent() && !repetido.get().getId().equals(f.getId())) {
            throw new ReglaException("codigo", "El código «" + codigo + "» ya lo usa «" + repetido.get().getNombre() + "»"
                    + (repetido.get().isActivo() ? "." : " (dado de baja). Reactívalo desde la lista."));
        }

        BigDecimal precio = dinero(f.getPrecioVenta());
        int minimo = entero(f.getStockMinimo(), "stockMinimo", "El stock mínimo");
        if (minimo < 0) throw new ReglaException("stockMinimo", "El stock mínimo no puede ser negativo.");
        if (minimo > MAX_CANTIDAD) throw new ReglaException("stockMinimo", "El stock mínimo no puede ser mayor a 100,000.");

        String proveedor = limpiar(f.getProveedor());
        if (proveedor.isEmpty()) throw new ReglaException("proveedor", "Escribe el proveedor.");
        if (proveedor.length() < 2 || proveedor.length() > 100)
            throw new ReglaException("proveedor", "El proveedor debe tener entre 2 y 100 caracteres.");

        Producto p;
        if (f.getId() == null) {
            p = new Producto(); // existencia 0 y activo por defecto
            p.setCreadoPor(usuarios.getReferenceById(usuarioId));
            p.setCreadoEn(LocalDateTime.now());
        } else {
            p = obtener(f.getId());
            p.setModificadoPor(usuarios.getReferenceById(usuarioId));
            p.setModificadoEn(LocalDateTime.now());
        }
        p.setNombre(nombre);
        p.setCategoria(categoria);
        p.setCodigo(codigo);
        p.setPrecioVenta(precio);
        p.setStockMinimo(minimo);
        p.setProveedor(proveedor);
        p.setRequiereReceta(f.isRequiereReceta());
        return productos.save(p);
    }

    /** Baja lógica (o reactivación). Nunca se borra el producto ni su historial. */
    public Producto cambiarEstado(Long id, Long usuarioId) {
        Producto p = obtener(id);
        p.setActivo(!p.isActivo());
        p.setModificadoPor(usuarios.getReferenceById(usuarioId));
        p.setModificadoEn(LocalDateTime.now());
        return productos.save(p);
    }

    // ---------- 6.2 Entradas (ADMIN y RECEPCIONISTA) ----------

    public MovimientoInventario registrarEntrada(EntradaForm f, Long usuarioId) {
        if (f.getProductoId() == null) throw new ReglaException("producto", "Elige el producto.");
        Producto p = productos.bloquear(f.getProductoId())
                .orElseThrow(() -> new ReglaException("producto", "El producto elegido no existe."));
        if (!p.isActivo()) {
            throw new ReglaException("producto", "«" + p.getNombre() + "» está dado de baja y no recibe entradas. Reactívalo primero.");
        }

        int cantidad = entero(f.getCantidad(), "cantidad", "La cantidad");
        if (cantidad <= 0) throw new ReglaException("cantidad", "La cantidad debe ser mayor a 0.");
        if (cantidad > MAX_CANTIDAD) throw new ReglaException("cantidad", "La cantidad no puede ser mayor a 100,000 por entrada.");
        if ((long) p.getExistencia() + cantidad > MAX_EXISTENCIA)
            throw new ReglaException("cantidad", "La existencia total no puede superar 10,000,000 de piezas.");

        String lote = limpiar(f.getLote());
        if (lote.isEmpty()) throw new ReglaException("lote", "Captura el lote.");
        if (lote.length() > 40) throw new ReglaException("lote", "El lote no puede tener más de 40 caracteres.");

        LocalDate caducidad = null;
        String textoFecha = limpiar(f.getCaducidad());
        if (textoFecha.isEmpty()) {
            if (p.getCategoria().isRequiereCaducidad())
                throw new ReglaException("caducidad", "La fecha de caducidad es obligatoria para medicamentos y vacunas.");
        } else {
            try {
                caducidad = LocalDate.parse(textoFecha);
            } catch (DateTimeParseException e) {
                throw new ReglaException("caducidad", "La fecha de caducidad no es válida.");
            }
            if (caducidad.isBefore(LocalDate.now()))
                throw new ReglaException("caducidad", "La fecha de caducidad no puede ser menor a hoy.");
        }

        p.setExistencia(p.getExistencia() + cantidad);
        if (caducidad != null && (p.getProximaCaducidad() == null || caducidad.isBefore(p.getProximaCaducidad()))) {
            p.setProximaCaducidad(caducidad);
        }
        productos.save(p);
        return guardarMovimiento(p, TipoMovimiento.ENTRADA, cantidad, lote, caducidad, null, usuarioId);
    }

    // ---------- Salidas (las usará Caja) ----------

    /**
     * Descuenta existencia de un producto activo y registra la SALIDA en el historial.
     * Lanza ReglaException si el producto está inactivo, la cantidad es <= 0 o no alcanza la existencia.
     * Debe llamarse dentro de la transacción del cobro: si algo falla, no se descuenta nada.
     *
     * @return el resultado, con {@code alertaBajoStock} true si la existencia quedó <= stock mínimo
     */
    public ResultadoSalida descontar(Long productoId, int cantidad, Long usuarioId, String motivo) {
        if (cantidad <= 0) throw new ReglaException("La cantidad a descontar debe ser mayor a 0.");
        Producto p = productos.bloquear(productoId).orElseThrow(() -> new ReglaException("El producto no existe."));
        if (!p.isActivo()) throw new ReglaException("«" + p.getNombre() + "» está dado de baja y no se puede vender.");
        if (p.getExistencia() < cantidad) {
            throw new ReglaException("No hay suficiente existencia de «" + p.getNombre() + "»: hay "
                    + p.getExistencia() + " y se piden " + cantidad + ".");
        }
        p.setExistencia(p.getExistencia() - cantidad);
        productos.save(p);
        guardarMovimiento(p, TipoMovimiento.SALIDA, cantidad, null, null, motivo, usuarioId);
        return new ResultadoSalida(p, p.getExistencia(), p.isBajoStock());
    }

    /** Devuelve existencia al cancelar un ticket pagado (movimiento ENTRADA con motivo). */
    public void devolverPorCancelacion(Long productoId, int cantidad, Long usuarioId, String motivo) {
        if (cantidad <= 0) return;
        Producto p = productos.bloquear(productoId).orElseThrow(() -> new ReglaException("El producto no existe."));
        p.setExistencia(p.getExistencia() + cantidad);
        productos.save(p);
        guardarMovimiento(p, TipoMovimiento.ENTRADA, cantidad, null, null, motivo, usuarioId);
    }

    // ---------- Utilidades ----------

    private MovimientoInventario guardarMovimiento(Producto p, TipoMovimiento tipo, int cantidad, String lote,
                                                   LocalDate caducidad, String motivo, Long usuarioId) {
        MovimientoInventario m = new MovimientoInventario();
        m.setProducto(p);
        m.setTipo(tipo);
        m.setCantidad(cantidad);
        m.setLote(lote);
        m.setCaducidad(caducidad);
        m.setMotivo(motivo == null || motivo.isBlank() ? null : limpiar(motivo).substring(0, Math.min(limpiar(motivo).length(), 120)));
        m.setUsuario(usuarios.getReferenceById(usuarioId));
        m.setFecha(LocalDateTime.now());
        return movimientos.save(m);
    }

    private static String limpiar(String s) {
        return s == null ? "" : s.trim().replaceAll("\\s+", " ");
    }

    private static int entero(String texto, String campo, String etiqueta) {
        String t = limpiar(texto);
        if (t.isEmpty()) throw new ReglaException(campo, etiqueta + " es obligatorio" + (etiqueta.startsWith("La ") ? "a." : "."));
        if (!t.matches("-?\\d{1,9}")) throw new ReglaException(campo, etiqueta + " debe ser un número entero, sin letras ni decimales.");
        return Integer.parseInt(t);
    }

    private static BigDecimal dinero(String texto) {
        String t = limpiar(texto);
        if (t.isEmpty()) throw new ReglaException("precioVenta", "Captura el precio de venta.");
        if (!t.matches("\\d{1,8}(\\.\\d{1,2})?"))
            throw new ReglaException("precioVenta", "El precio de venta debe ser un número positivo con máximo 2 decimales, ej. 125.50.");
        BigDecimal p = new BigDecimal(t);
        if (p.signum() <= 0) throw new ReglaException("precioVenta", "El precio de venta debe ser mayor a 0.");
        return p.setScale(2);
    }
}