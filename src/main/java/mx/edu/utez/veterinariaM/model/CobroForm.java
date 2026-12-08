package mx.edu.utez.veterinariaM.model;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class CobroForm {
    public static final int PRODUCTOS_VISIBLES = 5;

    private Long citaId;
    private String descuentoPorcentaje = "0";
    private String metodoPago = "EFECTIVO";
    private String montoRecibido;
    private String referenciaPago;
    private List<CobroProductoForm> productos = new ArrayList<>();

    public void rellenar() {
        while (productos.size() < PRODUCTOS_VISIBLES) productos.add(new CobroProductoForm());
    }

    @Getter
    @Setter
    public static class CobroProductoForm {
        private String productoId;
        private String cantidad;

        public boolean isVacio() {
            return (productoId == null || productoId.isBlank()) && (cantidad == null || cantidad.isBlank());
        }
    }
}
