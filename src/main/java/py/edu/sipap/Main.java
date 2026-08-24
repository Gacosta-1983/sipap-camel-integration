package py.edu.sipap;

import com.fasterxml.jackson.databind.ObjectMapper;

import com.fasterxml.jackson.databind.SerializationFeature;

import org.apache.camel.CamelContext;
import org.apache.camel.Exchange;
import org.apache.camel.ExchangePattern;
import org.apache.camel.builder.RouteBuilder;
import org.apache.camel.impl.DefaultCamelContext;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.Map;

import py.edu.sipap.config.ArtemisConfig;
import py.edu.sipap.generator.QrGenerator;
import py.edu.sipap.model.ResultadoTransferencia;
import py.edu.sipap.model.Transferencia;
import py.edu.sipap.routes.BancoMockRoute;
import py.edu.sipap.routes.RestApiRoute;
import py.edu.sipap.translator.TransferenciaTranslator;
import py.edu.sipap.validator.TransferenciaValidator;

public class Main {

    public static void main(String[] args) throws Exception {

        CamelContext context = new DefaultCamelContext();

        // =============================================================
        // TAREA 2 - CONEXION JMS CON APACHE ACTIVEMQ ARTEMIS
        // =============================================================
        ArtemisConfig.configurar(context);

        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.enable(SerializationFeature.INDENT_OUTPUT);

        // =============================================================
        // TAREA 2
        // RUTAS REST HACIA LOS BANCOS MOCK
        // =============================================================
        context.addRoutes(new BancoMockRoute());

        // =============================================================
        // TAREA 2
        // API REST DE ENTRADA DE TRANSFERENCIAS
        // =============================================================
        context.addRoutes(new RestApiRoute());

        // =============================================================
        // RUTAS PRINCIPALES SIPAP
        // =============================================================
        context.addRoutes(new RouteBuilder() {

            @Override
            public void configure() {

                // =====================================================
                // DEAD LETTER CHANNEL
                // =====================================================
                errorHandler(
                    deadLetterChannel("direct:dead-letter")
                        .maximumRedeliveries(0)
                );

                // =====================================================
                // CASO 1 - ITAU VALIDO
                // =====================================================
                from("timer:caso1?repeatCount=1&delay=1000")
                    .routeId("caso-1-itau")
                    .setHeader(
                        "id_transaccion",
                        constant("TX-TEST-001")
                    )
                    .process(exchange -> {

                        System.out.println();
                        System.out.println(
                            "========== CASO 1 - ITAU VALIDO =========="
                        );

                        exchange.getMessage().setBody(
                            QrGenerator.generarQr(
                                "0015",
                                "1234567890",
                                "15000",
                                "JUAN PEREZ",
                                "ASUNCION"
                            )
                        );
                    })
                    .to("direct:sipap-in");

                // =====================================================
                // CASO 2 - ATLAS VALIDO
                // =====================================================
                from("timer:caso2?repeatCount=1&delay=3000")
                    .routeId("caso-2-atlas")
                    .setHeader(
                        "id_transaccion",
                        constant("TX-TEST-002")
                    )
                    .process(exchange -> {

                        System.out.println();
                        System.out.println(
                            "========== CASO 2 - ATLAS VALIDO =========="
                        );

                        exchange.getMessage().setBody(
                            QrGenerator.generarQr(
                                "0007",
                                "9876543210",
                                "25000",
                                "MARIA LOPEZ",
                                "ASUNCION"
                            )
                        );
                    })
                    .to("direct:sipap-in");

                // =====================================================
                // CASO 3 - FAMILIAR VALIDO
                // =====================================================
                from("timer:caso3?repeatCount=1&delay=5000")
                    .routeId("caso-3-familiar")
                    .setHeader(
                        "id_transaccion",
                        constant("TX-TEST-003")
                    )
                    .process(exchange -> {

                        System.out.println();
                        System.out.println(
                            "======== CASO 3 - FAMILIAR VALIDO ========="
                        );

                        exchange.getMessage().setBody(
                            QrGenerator.generarQr(
                                "0020",
                                "5555555555",
                                "35000",
                                "CARLOS GOMEZ",
                                "ASUNCION"
                            )
                        );
                    })
                    .to("direct:sipap-in");

                // =====================================================
                // CASO 4 - BANCO DESCONOCIDO
                // =====================================================
                from("timer:caso4?repeatCount=1&delay=7000")
                    .routeId("caso-4-banco-desconocido")
                    .setHeader(
                        "id_transaccion",
                        constant("TX-TEST-004")
                    )
                    .process(exchange -> {

                        System.out.println();
                        System.out.println(
                            "====== CASO 4 - BANCO DESCONOCIDO ========="
                        );

                        exchange.getMessage().setBody(
                            QrGenerator.generarQr(
                                "9999",
                                "1111111111",
                                "45000",
                                "BANCO PRUEBA",
                                "ASUNCION"
                            )
                        );
                    })
                    .to("direct:sipap-in");

                // =====================================================
                // CASO 5 - LONGITUD TLV INCORRECTA
                // =====================================================
                from("timer:caso5?repeatCount=1&delay=9000")
                    .routeId("caso-5-tlv-invalido")
                    .setHeader(
                        "id_transaccion",
                        constant("TX-TEST-005")
                    )
                    .process(exchange -> {

                        System.out.println();
                        System.out.println(
                            "===== CASO 5 - LONGITUD TLV INCORRECTA ===="
                        );

                        String qr =
                            QrGenerator.generarQr(
                                "0015",
                                "1234567890",
                                "15000",
                                "TLV INVALIDO",
                                "ASUNCION"
                            );

                        // Eliminamos un carácter para provocar
                        // intencionalmente un TLV incorrecto.
                        qr = qr.substring(
                            0,
                            qr.length() - 1
                        );

                        exchange.getMessage().setBody(qr);
                    })
                    .to("direct:sipap-in");

                // =====================================================
                // CASO 6 - MONTO 10.000.000
                // =====================================================
                from("timer:caso6?repeatCount=1&delay=11000")
                    .routeId("caso-6-monto-maximo")
                    .setHeader(
                        "id_transaccion",
                        constant("TX-TEST-006")
                    )
                    .process(exchange -> {

                        System.out.println();
                        System.out.println(
                            "====== CASO 6 - MONTO 10.000.000 =========="
                        );

                        exchange.getMessage().setBody(
                            QrGenerator.generarQr(
                                "0015",
                                "1234567890",
                                "10000000",
                                "MONTO GRANDE",
                                "ASUNCION"
                            )
                        );
                    })
                    .to("direct:sipap-in");

                // =====================================================
                // CASO 7 - CRC INCORRECTO
                // =====================================================
                from("timer:caso7?repeatCount=1&delay=13000")
                    .routeId("caso-7-crc-invalido")
                    .setHeader(
                        "id_transaccion",
                        constant("TX-TEST-007")
                    )
                    .process(exchange -> {

                        System.out.println();
                        System.out.println(
                            "========== CASO 7 - CRC INVALIDO =========="
                        );

                        exchange.getMessage().setBody(
                            QrGenerator.generarQrConCrc(
                                "0015",
                                "1234567890",
                                "50000",
                                "CRC INVALIDO",
                                "ASUNCION",
                                "XXXX"
                            )
                        );
                    })
                    .to("direct:sipap-in");

                // =====================================================
                // MEDIADOR SIPAP
                // =====================================================
                from("direct:sipap-in")
                    .routeId("mediador-sipap")

                    // -------------------------------------------------
                    // WIRE TAP
                    // Copia del QR hacia auditoría
                    // -------------------------------------------------
                    .wireTap("direct:auditoria")

                    .log(
                        "MEDIADOR recibe ${header.id_transaccion}: ${body}"
                    )

                    // -------------------------------------------------
                    // MESSAGE TRANSLATOR
                    // QR TLV -> Modelo Canónico
                    // -------------------------------------------------
                    .process(exchange -> {

                        String qr =
                            exchange.getMessage()
                                .getBody(String.class);

                        String idTransaccion =
                            exchange.getMessage()
                                .getHeader(
                                    "id_transaccion",
                                    String.class
                                );

                        Transferencia transferencia =
                            TransferenciaTranslator.transformar(
                                idTransaccion,
                                qr
                            );

                        exchange.getMessage()
                            .setBody(transferencia);

                        System.out.println();
                        System.out.println(
                            "========== MODELO CANONICO JSON =========="
                        );

                        System.out.println(
                            objectMapper.writeValueAsString(
                                transferencia
                            )
                        );

                        System.out.println(
                            "=========================================="
                        );
                    })

                    // -------------------------------------------------
                    // VALIDACION DE NEGOCIO SOBRE EL MODELO CANONICO
                    // El monto se controla DESPUES de transformar el QR
                    // y ANTES de publicar en Artemis.
                    // -------------------------------------------------
                    .process(exchange -> {

                        Transferencia transferencia =
                            exchange.getMessage()
                                .getBody(Transferencia.class);

                        exchange.getMessage().setHeader("valida", true);

                        Number montoCanonico =
                            transferencia.getTransactionAmount();

                        if (
                            montoCanonico != null
                            && montoCanonico.doubleValue() > 10000000d
                        ) {

                            exchange.getMessage().setHeader(
                                "valida",
                                false
                            );

                            exchange.getMessage().setHeader(
                                "motivo_rechazo",
                                "El monto supera máximo permitido"
                            );

                            System.out.println();
                            System.out.println(
                                "====== VALIDACION MONTO MODELO CANONICO ======"
                            );
                            System.out.println(
                                "ID Transaccion: "
                                + transferencia.getIdTransaccion()
                            );
                            System.out.println(
                                "Monto canonico: "
                                + montoCanonico
                            );
                            System.out.println(
                                "Resultado: RECHAZADA antes de Artemis"
                            );
                            System.out.println(
                                "Motivo: El monto supera máximo permitido"
                            );
                            System.out.println(
                                "=============================================="
                            );

                            return;
                        }

                        /*
                         * Conservamos las validaciones heredadas de Tarea 1
                         * (por ejemplo CRC). La version anterior del validator
                         * rechazaba tambien exactamente 10.000.000; esa regla
                         * se neutraliza porque Tarea 2 exige aceptar <= 10M.
                         */
                        try {

                            TransferenciaValidator.validar(
                                transferencia
                            );

                        } catch (IllegalArgumentException e) {

                            boolean esReglaMontoAnterior =
                                montoCanonico != null
                                && montoCanonico.doubleValue() == 10000000d
                                && e.getMessage() != null
                                && e.getMessage().toLowerCase().contains("monto");

                            if (!esReglaMontoAnterior) {

                                exchange.getMessage().setHeader(
                                    "valida",
                                    false
                                );

                                exchange.getMessage().setHeader(
                                    "motivo_rechazo",
                                    e.getMessage()
                                );
                            }
                        }
                    })

                    // -------------------------------------------------
                    // MESSAGE FILTER
                    // Solo las transferencias validas llegan al broker.
                    // -------------------------------------------------
                    .choice()

                        .when(
                            header("valida").isEqualTo(false)
                        )
                            .to("direct:rechazadas")

                        .otherwise()
                            .to("direct:publicar-entrada")

                    .end();

                // =====================================================
                // AUDITORIA - WIRE TAP
                // =====================================================
                from("direct:auditoria")
                    .routeId("auditoria-sipap")
                    .process(exchange -> {

                        String idTransaccion =
                            exchange.getMessage()
                                .getHeader(
                                    "id_transaccion",
                                    String.class
                                );

                        String qr =
                            exchange.getMessage()
                                .getBody(String.class);

                        System.out.println();
                        System.out.println(
                            "========== AUDITORIA WIRE TAP =========="
                        );

                        System.out.println(
                            "ID Transaccion: "
                            + idTransaccion
                        );

                        System.out.println(
                            "QR recibido: "
                            + qr
                        );

                        System.out.println(
                            "========================================"
                        );
                    });

                // =====================================================
                // COLA DE ENTRADA ARTEMIS - TRANSFERENCIAS ACEPTADAS
                // =====================================================
                from("direct:publicar-entrada")
                    .routeId("publicador-jms-entrada")
                    .process(exchange -> {

                        Transferencia transferencia =
                            exchange.getMessage()
                                .getBody(Transferencia.class);

                        String idTransaccion =
                            transferencia.getIdTransaccion();

                        exchange.getMessage().setHeader(
                            "id_transaccion",
                            idTransaccion
                        );

                        exchange.getMessage().setHeader(
                            "JMSCorrelationID",
                            idTransaccion
                        );

                        exchange.getMessage().setBody(
                            objectMapper.writeValueAsString(
                                transferencia
                            )
                        );

                        System.out.println();
                        System.out.println(
                            ">>> PUBLICANDO EN ARTEMIS: sipap.entrada | "
                            + idTransaccion
                        );
                    })
                    .to(
                        ExchangePattern.InOnly,
                        "jms:queue:sipap.entrada"
                    );

                // =====================================================
                // CONSUMIDOR DE COLA DE ENTRADA
                // Valida fecha DESPUES de consumir desde Artemis.
                // Solo si la fecha es correcta enruta al banco.
                // =====================================================
                from("jms:queue:sipap.entrada")
                    .routeId("consumidor-entrada-jms")
                    .process(exchange -> {

                        String json =
                            exchange.getMessage()
                                .getBody(String.class);

                        Transferencia transferencia =
                            objectMapper.readValue(
                                json,
                                Transferencia.class
                            );

                        exchange.getMessage().setBody(
                            transferencia
                        );

                        exchange.getMessage().setHeader(
                            "id_transaccion",
                            transferencia.getIdTransaccion()
                        );

                        String fechaTransaccion =
                            exchange.getMessage().getHeader(
                                "fecha_transaccion",
                                String.class
                            );

                        /*
                         * Los casos automáticos heredados de Tarea 1 no
                         * traían fecha en header. Para conservarlos se toma
                         * la fecha actual; las peticiones REST sí conservan
                         * expresamente fecha_transaccion.
                         */
                        if (
                            fechaTransaccion == null
                            || fechaTransaccion.isBlank()
                        ) {
                            fechaTransaccion =
                                LocalDate.now(
                                    ZoneId.of("America/Asuncion")
                                ).toString();

                            exchange.getMessage().setHeader(
                                "fecha_transaccion",
                                fechaTransaccion
                            );
                        }

                        boolean fechaValida = false;

                        try {
                            LocalDate recibida =
                                LocalDate.parse(fechaTransaccion);

                            LocalDate actual =
                                LocalDate.now(
                                    ZoneId.of("America/Asuncion")
                                );

                            fechaValida =
                                recibida.equals(actual);

                        } catch (DateTimeParseException e) {
                            fechaValida = false;
                        }

                        exchange.getMessage().setHeader(
                            "fecha_valida",
                            fechaValida
                        );

                        System.out.println();
                        System.out.println(
                            "====== VALIDACION FECHA EN CONSUMIDOR ======"
                        );
                        System.out.println(
                            "ID Transaccion: "
                            + transferencia.getIdTransaccion()
                        );
                        System.out.println(
                            "Fecha recibida: "
                            + fechaTransaccion
                        );
                        System.out.println(
                            "Zona horaria: America/Asuncion"
                        );
                        System.out.println(
                            "Resultado fecha: "
                            + (
                                fechaValida
                                    ? "VALIDA"
                                    : "RECHAZADA"
                            )
                        );
                        System.out.println(
                            "============================================"
                        );

                        if (!fechaValida) {
                            exchange.getMessage().setHeader(
                                "motivo_rechazo",
                                "La fecha de transaccion no coincide con la fecha actual"
                            );
                        }
                    })

                    .choice()

                        .when(
                            header("fecha_valida")
                                .isEqualTo(false)
                        )
                            .to("direct:rechazadas")

                        .when(
                            simple(
                                "${body.merchantAccountInformation.codigoEntidad} == '0015'"
                            )
                        )
                            .to("direct:publicar-itau")

                        .when(
                            simple(
                                "${body.merchantAccountInformation.codigoEntidad} == '0007'"
                            )
                        )
                            .to("direct:publicar-atlas")

                        .when(
                            simple(
                                "${body.merchantAccountInformation.codigoEntidad} == '0020'"
                            )
                        )
                            .to("direct:publicar-familiar")

                        .otherwise()
                            .setHeader(
                                "motivo_rechazo",
                                constant(
                                    "Banco destino no reconocido"
                                )
                            )
                            .to("direct:rechazadas")

                    .end();

                // =====================================================
                // PUBLICADORES JMS - ACTIVE MQ ARTEMIS
                // El modelo canónico se serializa a JSON antes de enviarse
                // a las colas para evitar depender de ObjectMessage.
                // =====================================================
                from("direct:publicar-itau")
                    .routeId("publicador-jms-itau")
                    .process(exchange -> {
                        Transferencia transferencia =
                            exchange.getMessage().getBody(Transferencia.class);

                        String idTransaccion =
                            transferencia.getIdTransaccion();

                        exchange.getMessage().setHeader(
                            "id_transaccion",
                            idTransaccion
                        );

                        exchange.getMessage().setHeader(
                            "JMSCorrelationID",
                            idTransaccion
                        );

                        exchange.getMessage().setBody(
                            objectMapper.writeValueAsString(transferencia)
                        );

                        System.out.println();
                        System.out.println(
                            ">>> PUBLICANDO EN ARTEMIS: sipap.itau | "
                            + idTransaccion
                        );
                    })
                    .to(ExchangePattern.InOnly, "jms:queue:sipap.itau");

                from("direct:publicar-atlas")
                    .routeId("publicador-jms-atlas")
                    .process(exchange -> {
                        Transferencia transferencia =
                            exchange.getMessage().getBody(Transferencia.class);

                        String idTransaccion =
                            transferencia.getIdTransaccion();

                        exchange.getMessage().setHeader(
                            "id_transaccion",
                            idTransaccion
                        );

                        exchange.getMessage().setHeader(
                            "JMSCorrelationID",
                            idTransaccion
                        );

                        exchange.getMessage().setBody(
                            objectMapper.writeValueAsString(transferencia)
                        );

                        System.out.println();
                        System.out.println(
                            ">>> PUBLICANDO EN ARTEMIS: sipap.atlas | "
                            + idTransaccion
                        );
                    })
                    .to(ExchangePattern.InOnly, "jms:queue:sipap.atlas");

                from("direct:publicar-familiar")
                    .routeId("publicador-jms-familiar")
                    .process(exchange -> {
                        Transferencia transferencia =
                            exchange.getMessage().getBody(Transferencia.class);

                        String idTransaccion =
                            transferencia.getIdTransaccion();

                        exchange.getMessage().setHeader(
                            "id_transaccion",
                            idTransaccion
                        );

                        exchange.getMessage().setHeader(
                            "JMSCorrelationID",
                            idTransaccion
                        );

                        exchange.getMessage().setBody(
                            objectMapper.writeValueAsString(transferencia)
                        );

                        System.out.println();
                        System.out.println(
                            ">>> PUBLICANDO EN ARTEMIS: sipap.familiar | "
                            + idTransaccion
                        );
                    })
                    .to(ExchangePattern.InOnly, "jms:queue:sipap.familiar");

                // =====================================================
                // CONSUMIDOR ITAU
                // TAREA 2:
                // MODELO CANONICO -> REST MOCK -> RESPUESTA
                // =====================================================
                from("jms:queue:sipap.itau")
                    .routeId("consumidor-itau-jms")
                    .process(exchange -> {
                        String json = exchange.getMessage().getBody(String.class);
                        Transferencia transferencia =
                            objectMapper.readValue(json, Transferencia.class);
                        exchange.getMessage().setBody(transferencia);
                        System.out.println();
                        System.out.println(
                            "<<< CONSUMIDO DESDE ARTEMIS: sipap.itau | "
                            + transferencia.getIdTransaccion()
                        );
                    })

                    .process(exchange -> {

                        Transferencia transferencia =
                            exchange.getMessage()
                                .getBody(Transferencia.class);

                        // Conservamos el ID para correlación.
                        exchange.getMessage()
                            .setHeader(
                                "id_transaccion",
                                transferencia.getIdTransaccion()
                            );

                        System.out.println();
                        System.out.println(
                            ">>> CONSUMIDOR ITAU"
                        );

                        System.out.println(
                            objectMapper.writeValueAsString(
                                transferencia
                            )
                        );

                        // WireMock debe recibir JSON.
                        exchange.getMessage()
                            .setBody(
                                objectMapper.writeValueAsString(
                                    transferencia
                                )
                            );
                    })

                    // REQUEST-REPLY REST
                    .to("direct:banco-mock-itau")

                    .process(exchange -> {

                        String idTransaccion =
                            exchange.getMessage()
                                .getHeader(
                                    "id_transaccion",
                                    String.class
                                );

                        String respuestaBanco =
                            exchange.getMessage()
                                .getBody(String.class);

                        System.out.println();
                        System.out.println(
                            "====== RESPUESTA REST MOCK ITAU ======"
                        );

                        System.out.println(respuestaBanco);

                        ResultadoTransferencia resultado =
                            new ResultadoTransferencia(
                                idTransaccion,
                                "PROCESADA",
                                "Transferencia procesada exitosamente por ITAU"
                            );

                        exchange.getMessage()
                            .setBody(resultado);

                        System.out.println();
                        System.out.println(
                            "========== RESULTADO ITAU JSON =========="
                        );

                        System.out.println(
                            objectMapper.writeValueAsString(
                                resultado
                            )
                        );

                        System.out.println(
                            "========================================"
                        );
                    });

                // =====================================================
                // CONSUMIDOR ATLAS
                // =====================================================
                from("jms:queue:sipap.atlas")
                    .routeId("consumidor-atlas-jms")
                    .process(exchange -> {
                        String json = exchange.getMessage().getBody(String.class);
                        Transferencia transferencia =
                            objectMapper.readValue(json, Transferencia.class);
                        exchange.getMessage().setBody(transferencia);
                        System.out.println();
                        System.out.println(
                            "<<< CONSUMIDO DESDE ARTEMIS: sipap.atlas | "
                            + transferencia.getIdTransaccion()
                        );
                    })

                    .process(exchange -> {

                        Transferencia transferencia =
                            exchange.getMessage()
                                .getBody(Transferencia.class);

                        exchange.getMessage()
                            .setHeader(
                                "id_transaccion",
                                transferencia.getIdTransaccion()
                            );

                        System.out.println();
                        System.out.println(
                            ">>> CONSUMIDOR ATLAS"
                        );

                        System.out.println(
                            objectMapper.writeValueAsString(
                                transferencia
                            )
                        );

                        exchange.getMessage()
                            .setBody(
                                objectMapper.writeValueAsString(
                                    transferencia
                                )
                            );
                    })

                    // REQUEST-REPLY REST
                    .to("direct:banco-mock-atlas")

                    .process(exchange -> {

                        String idTransaccion =
                            exchange.getMessage()
                                .getHeader(
                                    "id_transaccion",
                                    String.class
                                );

                        String respuestaBanco =
                            exchange.getMessage()
                                .getBody(String.class);

                        System.out.println();
                        System.out.println(
                            "====== RESPUESTA REST MOCK ATLAS ======"
                        );

                        System.out.println(respuestaBanco);

                        Map<?, ?> respuestaMock =
                            objectMapper.readValue(
                                respuestaBanco,
                                Map.class
                            );

                        String estadoBanco =
                            respuestaMock.get("estado") != null
                                ? respuestaMock.get("estado").toString()
                                : "RECHAZADA";

                        String mensajeBanco =
                            respuestaMock.get("mensaje") != null
                                ? respuestaMock.get("mensaje").toString()
                                : "Respuesta del banco sin mensaje";

                        ResultadoTransferencia resultado;

                        if ("PROCESADA".equalsIgnoreCase(estadoBanco)) {

                            resultado =
                                new ResultadoTransferencia(
                                    idTransaccion,
                                    "PROCESADA",
                                    "Transferencia procesada exitosamente por ATLAS"
                                );

                        } else {

                            resultado =
                                new ResultadoTransferencia(
                                    idTransaccion,
                                    "RECHAZADA",
                                    mensajeBanco
                                );
                        }

                        exchange.getMessage()
                            .setBody(resultado);

                        System.out.println();
                        System.out.println(
                            "========== RESULTADO ATLAS JSON =========="
                        );

                        System.out.println(
                            objectMapper.writeValueAsString(
                                resultado
                            )
                        );

                        System.out.println(
                            "========================================="
                        );
                    });

                // =====================================================
                // CONSUMIDOR FAMILIAR
                // =====================================================
                from("jms:queue:sipap.familiar")
                    .routeId("consumidor-familiar-jms")
                    .process(exchange -> {
                        String json = exchange.getMessage().getBody(String.class);
                        Transferencia transferencia =
                            objectMapper.readValue(json, Transferencia.class);
                        exchange.getMessage().setBody(transferencia);
                        System.out.println();
                        System.out.println(
                            "<<< CONSUMIDO DESDE ARTEMIS: sipap.familiar | "
                            + transferencia.getIdTransaccion()
                        );
                    })

                    .process(exchange -> {

                        Transferencia transferencia =
                            exchange.getMessage()
                                .getBody(Transferencia.class);

                        exchange.getMessage()
                            .setHeader(
                                "id_transaccion",
                                transferencia.getIdTransaccion()
                            );

                        System.out.println();
                        System.out.println(
                            ">>> CONSUMIDOR FAMILIAR"
                        );

                        System.out.println(
                            objectMapper.writeValueAsString(
                                transferencia
                            )
                        );

                        exchange.getMessage()
                            .setBody(
                                objectMapper.writeValueAsString(
                                    transferencia
                                )
                            );
                    })

                    // REQUEST-REPLY REST
                    .to("direct:banco-mock-familiar")

                    .process(exchange -> {

                        String idTransaccion =
                            exchange.getMessage()
                                .getHeader(
                                    "id_transaccion",
                                    String.class
                                );

                        String respuestaBanco =
                            exchange.getMessage()
                                .getBody(String.class);

                        System.out.println();
                        System.out.println(
                            "===== RESPUESTA REST MOCK FAMILIAR ====="
                        );

                        System.out.println(respuestaBanco);

                        ResultadoTransferencia resultado =
                            new ResultadoTransferencia(
                                idTransaccion,
                                "PROCESADA",
                                "Transferencia procesada exitosamente por FAMILIAR"
                            );

                        exchange.getMessage()
                            .setBody(resultado);

                        System.out.println();
                        System.out.println(
                            "======= RESULTADO FAMILIAR JSON ========="
                        );

                        System.out.println(
                            objectMapper.writeValueAsString(
                                resultado
                            )
                        );

                        System.out.println(
                            "========================================="
                        );
                    });

                // =====================================================
                // TRANSFERENCIAS RECHAZADAS
                // =====================================================
                from("direct:rechazadas")
                    .routeId("transferencias-rechazadas")

                    .process(exchange -> {

                        String idTransaccion =
                            exchange.getMessage()
                                .getHeader(
                                    "id_transaccion",
                                    String.class
                                );

                        String motivo =
                            exchange.getMessage()
                                .getHeader(
                                    "motivo_rechazo",
                                    String.class
                                );

                        ResultadoTransferencia resultado =
                            new ResultadoTransferencia(
                                idTransaccion,
                                "RECHAZADA",
                                motivo
                            );

                        exchange.getMessage()
                            .setBody(resultado);

                        System.out.println();
                        System.out.println(
                            "======= RESULTADO RECHAZADO JSON ========="
                        );

                        System.out.println(
                            objectMapper.writeValueAsString(
                                resultado
                            )
                        );

                        System.out.println(
                            "========================================="
                        );
                    });

                // =====================================================
                // DEAD LETTER CHANNEL
                // =====================================================
                from("direct:dead-letter")
                    .routeId("dead-letter-channel")

                    .process(exchange -> {

                        String idTransaccion =
                            exchange.getMessage()
                                .getHeader(
                                    "id_transaccion",
                                    String.class
                                );

                        Exception exception =
                            exchange.getProperty(
                                Exchange.EXCEPTION_CAUGHT,
                                Exception.class
                            );

                        String motivo;

                        if (
                            exception != null
                            && exception.getMessage() != null
                        ) {

                            motivo = exception.getMessage();

                        } else {

                            motivo =
                                "Error técnico durante el procesamiento";
                        }

                        System.out.println();
                        System.out.println(
                            "========== DEAD LETTER CHANNEL =========="
                        );

                        System.out.println(
                            "ID Transaccion: "
                            + idTransaccion
                        );

                        System.out.println(
                            "Error tecnico: "
                            + motivo
                        );

                        System.out.println(
                            "========================================="
                        );

                        ResultadoTransferencia resultado =
                            new ResultadoTransferencia(
                                idTransaccion,
                                "RECHAZADA",
                                motivo
                            );

                        exchange.getMessage()
                            .setBody(resultado);

                        System.out.println();
                        System.out.println(
                            "====== RESULTADO DEAD LETTER JSON ========"
                        );

                        System.out.println(
                            objectMapper.writeValueAsString(
                                resultado
                            )
                        );

                        System.out.println(
                            "========================================="
                        );
                    });
            }
        });

        // =============================================================
        // INICIO APACHE CAMEL
        // =============================================================
        context.start();

        System.out.println(
            "=============================================="
        );

        System.out.println(
            " SIPAP - TAREA 2"
        );

        System.out.println(
            " APACHE CAMEL + ARTEMIS JMS + REST MOCK"
        );

        System.out.println(
            " ITAU / ATLAS / FAMILIAR"
        );

        System.out.println(
            " JMS ARTEMIS + REQUEST-REPLY ACTIVADOS"
        );

        System.out.println(
            " COLA ENTRADA ARTEMIS: sipap.entrada"
        );

        System.out.println(
            " WIRE TAP DE AUDITORIA ACTIVADO"
        );

        System.out.println(
            " DEAD LETTER CHANNEL ACTIVADO"
        );

        System.out.println(
            " API REST ACTIVA: POST http://localhost:8081/api/transferencias"
        );

        System.out.println(
            "=============================================="
        );

        // Mantiene Camel activo para permitir pruebas manuales de la API REST.
        // Para detener la aplicación usar Ctrl + C.
        Thread.currentThread().join();
    }
}