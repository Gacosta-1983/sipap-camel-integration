package py.edu.sipap.validator;

import java.util.Set;

import py.edu.sipap.model.MerchantAccountInformation;
import py.edu.sipap.model.Transferencia;

public class TransferenciaValidator {

    private static final Set<String> BANCOS_RECONOCIDOS = Set.of(
        "0015", // ITAU
        "0007", // ATLAS
        "0020"  // FAMILIAR
    );

    public static void validar(Transferencia transferencia) {

        if (transferencia == null) {
            throw new IllegalArgumentException(
                "La transferencia no puede ser nula"
            );
        }

        // Payload Format Indicator
        if (!"01".equals(
                transferencia.getPayloadFormatIndicator())) {

            throw new IllegalArgumentException(
                "Payload Format Indicator inválido"
            );
        }

        // Point of Initiation Method
        String tipoQr =
            transferencia.getPointOfInitiationMethod();

        if (!"11".equals(tipoQr)
                && !"12".equals(tipoQr)) {

            throw new IllegalArgumentException(
                "Point of Initiation Method inválido"
            );
        }

        // Merchant Account Information
        MerchantAccountInformation merchant =
            transferencia.getMerchantAccountInformation();

        if (merchant == null) {
            throw new IllegalArgumentException(
                "Merchant Account Information ausente"
            );
        }

        // GUID obligatorio
        if (!"py.gov.bcp.sip".equals(
                merchant.getGloballyUniqueIdentifier())) {

            throw new IllegalArgumentException(
                "GUID de SIP inválido"
            );
        }

        // Banco destino
        if (merchant.getCodigoEntidad() == null
                || merchant.getCodigoEntidad().isBlank()) {

            throw new IllegalArgumentException(
                "Código de entidad ausente"
            );
        }

        if (!BANCOS_RECONOCIDOS.contains(
                merchant.getCodigoEntidad())) {

            throw new IllegalArgumentException(
                "Banco destino desconocido: "
                + merchant.getCodigoEntidad()
            );
        }

        // Número de cuenta
        if (merchant.getNumeroCuenta() == null
                || merchant.getNumeroCuenta().isBlank()) {

            throw new IllegalArgumentException(
                "Número de cuenta ausente"
            );
        }

        // Moneda PYG
        if (!"600".equals(
                transferencia.getTransactionCurrency())) {

            throw new IllegalArgumentException(
                "Moneda inválida. Se esperaba PYG (600)"
            );
        }

        // QR dinámico: monto obligatorio y positivo
        if ("12".equals(tipoQr)) {

            if (transferencia.getTransactionAmount() == null) {
                throw new IllegalArgumentException(
                    "Monto obligatorio para QR dinámico"
                );
            }

            if (transferencia.getTransactionAmount() <= 0) {
                throw new IllegalArgumentException(
                    "El monto debe ser mayor a cero"
                );
            }
        }

        // Regla de la consigna
        if (transferencia.getTransactionAmount() != null
                && transferencia.getTransactionAmount()
                    >= 10_000_000L) {

            throw new IllegalArgumentException(
                "El monto supera o iguala el máximo permitido"
            );
        }

        // País
        if (transferencia.getCountryCode() == null
                || transferencia.getCountryCode().isBlank()) {

            throw new IllegalArgumentException(
                "Código de país ausente"
            );
        }

        // Nombre del comercio
        if (transferencia.getMerchantName() == null
                || transferencia.getMerchantName().isBlank()) {

            throw new IllegalArgumentException(
                "Nombre del comercio ausente"
            );
        }

        // Ciudad
        if (transferencia.getMerchantCity() == null
                || transferencia.getMerchantCity().isBlank()) {

            throw new IllegalArgumentException(
                "Ciudad del comercio ausente"
            );
        }

        // CRC dummy
        if (!"A1B2".equals(
                transferencia.getCrc())) {

            throw new IllegalArgumentException(
                "Checksum inválido. Se esperaba A1B2"
            );
        }
    }
}