package mx.edu.utez.veterinariaM.controller;

import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.*;
import mx.edu.utez.veterinariaM.service.ProductoService;
import mx.edu.utez.veterinariaM.service.ReglaException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

/**
 * Módulo 6: inventario. Consulta (ADMIN, RECEPCIONISTA, VETERINARIO), entradas
 * (ADMIN, RECEPCIONISTA), productos (ADMIN).
 */
@Controller
@RequestMapping("/inventario")
@RequiredArgsConstructor
public class InventarioController {
    private final ProductoService productos;

    // ---------- 6.3 Consulta ----------

    @GetMapping
    public String lista(@RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) CategoriaProducto categoria,
            @RequestParam(defaultValue = "false") boolean soloBajo,
            @RequestParam(required = false) Boolean activo,
            @RequestParam(defaultValue = "0") int pagina,
            @SessionAttribute("yo") SesionUsuario yo, Model model) {
        // Solo el ADMIN ve productos dados de baja
        Boolean filtroActivo = yo.es("ADMIN") ? activo : Boolean.TRUE;
        model.addAttribute("pagina", productos.buscar(q, categoria, soloBajo, filtroActivo, pagina));
        model.addAttribute("q", q);
        model.addAttribute("categoria", categoria);
        model.addAttribute("soloBajo", soloBajo);
        model.addAttribute("activo", filtroActivo);
        model.addAttribute("categorias", CategoriaProducto.values());
        model.addAttribute("totalBajoStock", productos.contarBajoStock());
        return "inventario/lista";
    }

    @GetMapping("/{id}/movimientos")
    public String movimientos(@PathVariable Long id, @RequestParam(defaultValue = "0") int pagina, Model model) {
        model.addAttribute("producto", productos.obtener(id));
        model.addAttribute("pagina", productos.historial(id, pagina));
        return "inventario/movimientos";
    }

    // ---------- 6.2 Entradas ----------

    @GetMapping("/entrada")
    public String entrada(@RequestParam(required = false) Long producto, Model model) {
        EntradaForm form = new EntradaForm();
        form.setProductoId(producto);
        return vistaEntrada(form, model);
    }

    @PostMapping("/entrada")
    public String registrarEntrada(@ModelAttribute("form") EntradaForm form, @SessionAttribute("yo") SesionUsuario yo,
            Model model, RedirectAttributes ra) {
        try {
            MovimientoInventario m = productos.registrarEntrada(form, yo.getId());
            ra.addFlashAttribute("ok", "Entrada registrada: +" + m.getCantidad() + " de «" + m.getProducto().getNombre()
                    + "» (lote " + m.getLote() + "). Existencia actual: " + m.getProducto().getExistencia() + ".");
            return "redirect:/inventario";
        } catch (ReglaException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("campoError", e.getCampo());
            return vistaEntrada(form, model);
        }
    }

    private String vistaEntrada(EntradaForm form, Model model) {
        model.addAttribute("form", form);
        model.addAttribute("lista", productos.activos());
        model.addAttribute("hoy", LocalDate.now());
        return "inventario/entrada";
    }

    // ---------- 6.1 Productos (solo ADMIN; ver AuthInterceptor) ----------

    @GetMapping("/productos/nuevo")
    public String nuevo(Model model) {
        return vistaProducto(new ProductoForm(), model);
    }

    @GetMapping("/productos/{id}/editar")
    public String editar(@PathVariable Long id, Model model) {
        Producto p = productos.obtener(id);
        ProductoForm f = new ProductoForm();
        f.setId(p.getId());
        f.setNombre(p.getNombre());
        f.setCategoria(p.getCategoria().name());
        f.setCodigo(p.getCodigo());
        f.setPrecioVenta(p.getPrecioVenta().toPlainString());
        f.setStockMinimo(String.valueOf(p.getStockMinimo()));
        f.setProveedor(p.getProveedor());
        f.setRequiereReceta(p.isRequiereReceta());
        return vistaProducto(f, model);
    }

    @PostMapping("/productos/guardar")
    public String guardar(@ModelAttribute("form") ProductoForm form, @SessionAttribute("yo") SesionUsuario yo,
            Model model, RedirectAttributes ra) {
        boolean nuevo = form.getId() == null;
        try {
            Producto p = productos.guardar(form, yo.getId());
            ra.addFlashAttribute("ok", nuevo
                    ? "«" + p.getNombre()
                            + "» quedó registrado con existencia 0. Registra su primera entrada para venderlo."
                    : "Guardamos los cambios de «" + p.getNombre() + "».");
            return "redirect:/inventario";
        } catch (ReglaException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("campoError", e.getCampo());
            return vistaProducto(form, model);
        }
    }

    @PostMapping("/productos/{id}/estado")
    public String estado(@PathVariable Long id, @SessionAttribute("yo") SesionUsuario yo, RedirectAttributes ra) {
        Producto p = productos.cambiarEstado(id, yo.getId());
        ra.addFlashAttribute("ok", "«" + p.getNombre() + "»" + (p.isActivo()
                ? " está activo de nuevo."
                : " quedó dado de baja. Su historial se conserva y ya no recibe entradas ni ventas."));
        return "redirect:/inventario";
    }

    private String vistaProducto(ProductoForm form, Model model) {
        model.addAttribute("form", form);
        model.addAttribute("categorias", CategoriaProducto.values());
        return "inventario/form";
    }
}