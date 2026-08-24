package py.edu.sipap.routes;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.camel.Exchange;
import org.apache.camel.builder.RouteBuilder;
import org.apache.camel.model.rest.RestBindingMode;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class RestApiRoute extends RouteBuilder {

    private final ObjectMapper objectMapper = new ObjectMapper();

    /*
     * IDEMPOTENT RECEIVER simple/local.
     * Se conserva durante la ejecución de esta instancia.
     * Al reiniciar la aplicación el repositorio vuelve a quedar vacío.
     */
    private static final Set<String> IDS_PROCESADOS =
            ConcurrentHashMap.newKeySet();

    @Override
    public void configure() throws Exception {

        // ============================================================
        // API REST DE ENTRADA
        // ============================================================
        restConfiguration()
                .component("netty-http")
                .host("0.0.0.0")
                .port(8081)
                .bindingMode(RestBindingMode.off);

        rest("/api")
                .post("/transferencias")
                .consumes("application/json")
                .produces("application/json")
                .to("direct:api-transferencias");

        // ============================================================
        // RECEPCION DEL CONTRATO JSON
        // ============================================================
        from("direct:api-transferencias")
                .routeId("api-rest-transferencias")

                .process(exchange -> {

                    String body =
                            exchange.getMessage()
                                    .getBody(String.class);

                    Map<?, ?> request;

                    try {
                        request =
                                objectMapper.readValue(
                                        body,
                                        Map.class
                                );
                    } catch (Exception e) {

                        Map<String, Object> respuesta =
                                new LinkedHashMap<>();

                        respuesta.put(
                                "estado",
                                "RECHAZADA"
                        );

                        respuesta.put(
                                "mensaje",
                                "JSON de entrada invalido"
                        );

                        prepararRespuesta(
                                exchange,
                                400,
                                respuesta
                        );

                        exchange.setProperty(
                                "apiContratoValido",
                                false
                        );

                        return;
                    }

                    String idTransaccion =
                            request.get("id_transaccion") != null
                                    ? request.get("id_transaccion").toString()
                                    : null;

                    String fechaTransaccion =
                            request.get("fecha_transaccion") != null
                                    ? request.get("fecha_transaccion").toString()
                                    : null;

                    String qr =
                            request.get("qr") != null
                                    ? request.get("qr").toString()
                                    : null;

                    String monto =
                            request.get("monto") != null
                                    ? request.get("monto").toString()
                                    : null;

                    // =================================================
                    // CAMPOS OBLIGATORIOS
                    // =================================================
                    if (
                            idTransaccion == null ||
                            idTransaccion.isBlank() ||

                            fechaTransaccion == null ||
                            fechaTransaccion.isBlank() ||

                            qr == null ||
                            qr.isBlank() ||

                            monto == null ||
                            monto.isBlank()
                    ) {

                        Map<String, Object> respuesta =
                                new LinkedHashMap<>();

                        respuesta.put(
                                "id_transaccion",
                                idTransaccion
                        );

                        respuesta.put(
                                "estado",
                                "RECHAZADA"
                        );

                        respuesta.put(
                                "mensaje",
                                "Faltan campos obligatorios: "
                                        + "id_transaccion, "
                                        + "fecha_transaccion, "
                                        + "qr o monto"
                        );

                        prepararRespuesta(
                                exchange,
                                400,
                                respuesta
                        );

                        exchange.setProperty(
                                "apiContratoValido",
                                false
                        );

                        return;
                    }

                    // =================================================
                    // FORMATO DE FECHA
                    // La igualdad con la fecha actual NO se valida aquí.
                    // Esa regla se ejecuta en el consumidor de Artemis.
                    // =================================================
                    try {
                        LocalDate.parse(fechaTransaccion);
                    } catch (DateTimeParseException e) {

                        Map<String, Object> respuesta =
                                new LinkedHashMap<>();

                        respuesta.put(
                                "id_transaccion",
                                idTransaccion
                        );

                        respuesta.put(
                                "estado",
                                "RECHAZADA"
                        );

                        respuesta.put(
                                "mensaje",
                                "Formato de fecha invalido. Use yyyy-MM-dd"
                        );

                        prepararRespuesta(
                                exchange,
                                400,
                                respuesta
                        );

                        exchange.setProperty(
                                "apiContratoValido",
                                false
                        );

                        return;
                    }

                    // =================================================
                    // IDEMPOTENT RECEIVER - DETECCION PREVIA
                    // =================================================
                    if (IDS_PROCESADOS.contains(idTransaccion)) {

                        Map<String, Object> respuesta =
                                new LinkedHashMap<>();

                        respuesta.put(
                                "id_transaccion",
                                idTransaccion
                        );

                        respuesta.put(
                                "estado",
                                "RECHAZADA"
                        );

                        respuesta.put(
                                "mensaje",
                                "Transaccion duplicada: id_transaccion ya procesado"
                        );

                        prepararRespuesta(
                                exchange,
                                409,
                                respuesta
                        );

                        exchange.setProperty(
                                "apiContratoValido",
                                false
                        );

                        System.out.println();
                        System.out.println(
                                "========== IDEMPOTENT RECEIVER =========="
                        );
                        System.out.println(
                                "ID duplicado: "
                                        + idTransaccion
                        );
                        System.out.println(
                                "Accion: no se vuelve a publicar"
                        );
                        System.out.println(
                                "========================================="
                        );

                        return;
                    }

                    // =================================================
                    // PROPAGACION
                    // =================================================
                    exchange.getMessage().setHeader(
                            "id_transaccion",
                            idTransaccion
                    );

                    exchange.getMessage().setHeader(
                            "fecha_transaccion",
                            fechaTransaccion
                    );

                    exchange.getMessage().setHeader(
                            "monto",
                            monto
                    );

                    /*
                     * Se conserva la cadena QR exactamente como fue recibida.
                     * El mediador la transforma a modelo canonico.
                     */
                    exchange.getMessage().setBody(qr);

                    exchange.setProperty(
                            "apiContratoValido",
                            true
                    );

                    System.out.println();
                    System.out.println(
                            "========== API REST - TRANSFERENCIA RECIBIDA =========="
                    );
                    System.out.println(
                            "ID Transaccion: "
                                    + idTransaccion
                    );
                    System.out.println(
                            "Fecha: "
                                    + fechaTransaccion
                    );
                    System.out.println(
                            "Monto informado: "
                                    + monto
                    );
                    System.out.println(
                            "QR recibido sin modificar: "
                                    + qr
                    );
                    System.out.println(
                            "======================================================="
                    );
                })

                // =====================================================
                // SOLO SI EL CONTRATO ES VALIDO PASA AL MEDIADOR.
                // Se evita un choice anidado para que Camel no interprete
                // dos bloques otherwise() dentro del mismo ChoiceDefinition.
                // =====================================================
                .choice()

                    .when(
                            exchangeProperty("apiContratoValido")
                                    .isEqualTo(true)
                    )

                        .to("direct:sipap-in")

                        .process(exchange -> {

                            String idTransaccion =
                                    exchange.getMessage()
                                            .getHeader(
                                                    "id_transaccion",
                                                    String.class
                                            );

                            Boolean valida =
                                    exchange.getMessage()
                                            .getHeader(
                                                    "valida",
                                                    Boolean.class
                                            );

                            /*
                             * Si el mediador rechazó la transferencia
                             * (monto > 10.000.000, CRC inválido,
                             * banco desconocido, etc.), devolvemos
                             * respuesta RECHAZADA.
                             */
                            if (Boolean.FALSE.equals(valida)) {

                                String motivo =
                                        exchange.getMessage()
                                                .getHeader(
                                                        "motivo_rechazo",
                                                        String.class
                                                );

                                Map<String, Object> respuesta =
                                        new LinkedHashMap<>();

                                respuesta.put(
                                        "id_transaccion",
                                        idTransaccion
                                );

                                respuesta.put(
                                        "estado",
                                        "RECHAZADA"
                                );

                                respuesta.put(
                                        "mensaje",
                                        motivo
                                );

                                prepararRespuesta(
                                        exchange,
                                        400,
                                        respuesta
                                );

                                return;
                            }

                            /*
                             * Si llegó aquí, ya pasó la transformación
                             * al modelo canónico y las reglas previas
                             * a Artemis. La ruta del mediador publicó
                             * la transferencia en sipap.entrada.
                             */
                            IDS_PROCESADOS.add(
                                    idTransaccion
                            );

                            Map<String, Object> respuesta =
                                    new LinkedHashMap<>();

                            respuesta.put(
                                    "id_transaccion",
                                    idTransaccion
                            );

                            respuesta.put(
                                    "estado",
                                    "ACEPTADA_PARA_PROCESAMIENTO"
                            );

                            respuesta.put(
                                    "mensaje",
                                    "Transferencia enviada a la cola"
                            );

                            prepararRespuesta(
                                    exchange,
                                    202,
                                    respuesta
                            );

                            System.out.println();
                            System.out.println(
                                    "========== API REST - RESPUESTA =========="
                            );

                            System.out.println(
                                    objectMapper.writeValueAsString(
                                            respuesta
                                    )
                            );

                            System.out.println(
                                    "=========================================="
                            );
                        })

                    .otherwise()

                        .log(
                                "Peticion REST rechazada antes del mediador"
                        )

                .end();
    }

    private void prepararRespuesta(
            Exchange exchange,
            int codigoHttp,
            Map<String, Object> respuesta
    ) throws Exception {

        exchange.getMessage().setHeader(
                Exchange.HTTP_RESPONSE_CODE,
                codigoHttp
        );

        exchange.getMessage().setHeader(
                Exchange.CONTENT_TYPE,
                "application/json"
        );

        exchange.getMessage().setBody(
                objectMapper.writeValueAsString(
                        respuesta
                )
        );
    }
}