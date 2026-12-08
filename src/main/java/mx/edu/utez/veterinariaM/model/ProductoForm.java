package mx.edu.utez.veterinariaM.model;

import lombok.Getter;
import lombok.Setter;

/** Datos del formulario de producto; llegan como texto para validarlos con mensajes claros. */
@Getter
@Setter
public class ProductoForm {
    private Long id;
    private String nombre;
    private String categoria;
    private String codigo;
    private String precioVenta;
    private String stockMinimo;
    private String proveedor;
    private boolean requiereReceta;
}