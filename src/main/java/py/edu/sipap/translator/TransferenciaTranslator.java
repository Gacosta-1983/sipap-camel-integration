package py.edu.sipap.translator;

import java.util.Map;

import py.edu.sipap.model.MerchantAccountInformation;
import py.edu.sipap.model.Transferencia;
import py.edu.sipap.parser.TlvParser;

public class TransferenciaTranslator {

    public static Transferencia transformar(
            String idTransaccion,
            String qr) {

        Map<String, String> campos = TlvParser.parse(qr);

        Map<String, String> merchant =
            TlvParser.parseMerchantAccount(
                campos.get("32")
            );

        MerchantAccountInformation merchantInfo =
            new MerchantAccountInformation();

        merchantInfo.setGloballyUniqueIdentifier(
            merchant.get("00")
        );

        merchantInfo.setCodigoEntidad(
            merchant.get("01")
        );

        merchantInfo.setNumeroCuenta(
            merchant.get("02")
        );

        Transferencia transferencia =
            new Transferencia();

        transferencia.setIdTransaccion(
            idTransaccion
        );

        transferencia.setPayloadFormatIndicator(
            campos.get("00")
        );

        transferencia.setPointOfInitiationMethod(
            campos.get("01")
        );

        transferencia.setMerchantAccountInformation(
            merchantInfo
        );

        transferencia.setMerchantCategoryCode(
            campos.get("52")
        );

        transferencia.setTransactionCurrency(
            campos.get("53")
        );

        if (campos.get("54") != null) {
            transferencia.setTransactionAmount(
                Long.parseLong(campos.get("54"))
            );
        }

        transferencia.setCountryCode(
            campos.get("58")
        );

        transferencia.setMerchantName(
            campos.get("59")
        );

        transferencia.setMerchantCity(
            campos.get("60")
        );

        transferencia.setCrc(
            campos.get("63")
        );

        return transferencia;
    }
}