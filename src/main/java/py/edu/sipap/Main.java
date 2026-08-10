package py.edu.sipap;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import org.apache.camel.CamelContext;
import org.apache.camel.Exchange;
import org.apache.camel.builder.RouteBuilder;
import org.apache.camel.impl.DefaultCamelContext;

import py.edu.sipap.generator.QrGenerator;
import py.edu.sipap.model.ResultadoTransferencia;
import py.edu.sipap.model.Transferencia;
import py.edu.sipap.translator.TransferenciaTranslator;
import py.edu.sipap.validator.TransferenciaValidator;

public class Main {

    public static void main(String[] args) throws Exception {

        CamelContext context = new DefaultCamelContext();

        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.enable(SerializationFeature.INDENT_OUTPUT);

        context.addRoutes(new RouteBuilder() {

            @Override
            public void configure() {

                // =====================================================
                // DEAD LETTER CHANNEL
                // Maneja errores técnicos producidos durante
                // parsing, transformación u otros errores no controlados.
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

                    // Correlation Identifier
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
                // Este caso debe terminar en DEAD LETTER CHANNEL.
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

                        // Provocamos intencionalmente un TLV inválido.
                        // El Tag 63 declara longitud 04,
                        // pero quedan solamente 3 caracteres.
                        qr = qr.substring(
                            0,
                            qr.length() - 1
                        );

                        exchange.getMessage().setBody(qr);
                    })

                    .to("direct:sipap-in");


                // =====================================================
                // CASO 6 - MONTO >= 10.000.000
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

                    // =================================================
                    // WIRE TAP
                    // Envía una copia del QR original a auditoría.
                    // El flujo principal continúa normalmente.
                    // =================================================
                    .wireTap("direct:auditoria")

                    .log(
                        "MEDIADOR recibe ${header.id_transaccion}: ${body}"
                    )

                    // =================================================
                    // MESSAGE TRANSLATOR
                    // QR TLV -> Modelo canónico Transferencia
                    // =================================================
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

                    // =================================================
                    // VALIDACION
                    // =================================================
                    .process(exchange -> {

                        Transferencia transferencia =
                            exchange.getMessage()
                                .getBody(Transferencia.class);

                        try {

                            TransferenciaValidator.validar(
                                transferencia
                            );

                            exchange.getMessage()
                                .setHeader(
                                    "valida",
                                    true
                                );

                        } catch (IllegalArgumentException e) {

                            // Error de negocio controlado.
                            exchange.getMessage()
                                .setHeader(
                                    "valida",
                                    false
                                );

                            exchange.getMessage()
                                .setHeader(
                                    "motivo_rechazo",
                                    e.getMessage()
                                );
                        }
                    })

                    // =================================================
                    // MESSAGE FILTER + CONTENT-BASED ROUTER
                    // =================================================
                    .choice()

                        // Mensaje inválido por regla de negocio
                        .when(
                            header("valida").isEqualTo(false)
                        )
                            .to("direct:rechazadas")

                        // ITAU
                        .when(
                            simple(
                                "${body.merchantAccountInformation.codigoEntidad} == '0015'"
                            )
                        )
                            .to("direct:itau")

                        // ATLAS
                        .when(
                            simple(
                                "${body.merchantAccountInformation.codigoEntidad} == '0007'"
                            )
                        )
                            .to("direct:atlas")

                        // FAMILIAR
                        .when(
                            simple(
                                "${body.merchantAccountInformation.codigoEntidad} == '0020'"
                            )
                        )
                            .to("direct:familiar")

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
                // AUDITORIA
                // PATRON EIP: WIRE TAP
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
                // CONSUMIDOR ITAU
                // =====================================================
                from("direct:itau")
                    .routeId("consumidor-itau")

                    .process(exchange -> {

                        Transferencia transferencia =
                            exchange.getMessage()
                                .getBody(Transferencia.class);

                        System.out.println();
                        System.out.println(
                            ">>> CONSUMIDOR ITAU"
                        );

                        System.out.println(
                            objectMapper.writeValueAsString(
                                transferencia
                            )
                        );

                        ResultadoTransferencia resultado =
                            new ResultadoTransferencia(
                                transferencia.getIdTransaccion(),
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
                from("direct:atlas")
                    .routeId("consumidor-atlas")

                    .process(exchange -> {

                        Transferencia transferencia =
                            exchange.getMessage()
                                .getBody(Transferencia.class);

                        System.out.println();
                        System.out.println(
                            ">>> CONSUMIDOR ATLAS"
                        );

                        System.out.println(
                            objectMapper.writeValueAsString(
                                transferencia
                            )
                        );

                        ResultadoTransferencia resultado =
                            new ResultadoTransferencia(
                                transferencia.getIdTransaccion(),
                                "PROCESADA",
                                "Transferencia procesada exitosamente por ATLAS"
                            );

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
                from("direct:familiar")
                    .routeId("consumidor-familiar")

                    .process(exchange -> {

                        Transferencia transferencia =
                            exchange.getMessage()
                                .getBody(Transferencia.class);

                        System.out.println();
                        System.out.println(
                            ">>> CONSUMIDOR FAMILIAR"
                        );

                        System.out.println(
                            objectMapper.writeValueAsString(
                                transferencia
                            )
                        );

                        ResultadoTransferencia resultado =
                            new ResultadoTransferencia(
                                transferencia.getIdTransaccion(),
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
                // Errores de validación / negocio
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
                // Errores técnicos de parsing / transformación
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

                        if (exception != null
                                && exception.getMessage() != null) {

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
        // INICIO DE APACHE CAMEL
        // =============================================================
        context.start();

        System.out.println(
            "=============================================="
        );

        System.out.println(
            " SIPAP - PRUEBAS AUTOMATICAS"
        );

        System.out.println(
            " 7 ESCENARIOS OBLIGATORIOS"
        );

        System.out.println(
            " WIRE TAP DE AUDITORIA ACTIVADO"
        );

        System.out.println(
            " DEAD LETTER CHANNEL ACTIVADO"
        );

        System.out.println(
            "=============================================="
        );

        // Tiempo suficiente para ejecutar todos los casos.
        Thread.sleep(17000);

        context.stop();
    }
}