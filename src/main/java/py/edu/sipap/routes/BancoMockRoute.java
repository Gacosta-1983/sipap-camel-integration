package py.edu.sipap.routes;

import org.apache.camel.Exchange;
import org.apache.camel.builder.RouteBuilder;

public class BancoMockRoute extends RouteBuilder {

    @Override
    public void configure() {

        // =====================================================
        // BANCO MOCK - ITAU
        // =====================================================
        from("direct:banco-mock-itau")
            .routeId("banco-mock-itau")
            .setHeader(
                Exchange.HTTP_METHOD,
                constant("POST")
            )
            .setHeader(
                Exchange.CONTENT_TYPE,
                constant("application/json")
            )
            .log(
                "Enviando ${header.id_transaccion} al banco mock ITAU"
            )
            .to(
                "http://localhost:8080/api/transferencias/itau"
                + "?throwExceptionOnFailure=false"
            )
            .log(
                "Respuesta banco mock ITAU para "
                + "${header.id_transaccion}: ${body}"
            );

        // =====================================================
        // BANCO MOCK - ATLAS
        // =====================================================
        from("direct:banco-mock-atlas")
            .routeId("banco-mock-atlas")
            .setHeader(
                Exchange.HTTP_METHOD,
                constant("POST")
            )
            .setHeader(
                Exchange.CONTENT_TYPE,
                constant("application/json")
            )
            .log(
                "Enviando ${header.id_transaccion} al banco mock ATLAS"
            )
            .to(
                "http://localhost:8080/api/transferencias/atlas"
                + "?throwExceptionOnFailure=false"
            )
            .log(
                "Respuesta banco mock ATLAS para "
                + "${header.id_transaccion}: ${body}"
            );

        // =====================================================
        // BANCO MOCK - FAMILIAR
        // =====================================================
        from("direct:banco-mock-familiar")
            .routeId("banco-mock-familiar")
            .setHeader(
                Exchange.HTTP_METHOD,
                constant("POST")
            )
            .setHeader(
                Exchange.CONTENT_TYPE,
                constant("application/json")
            )
            .log(
                "Enviando ${header.id_transaccion} "
                + "al banco mock FAMILIAR"
            )
            .to(
                "http://localhost:8080/api/transferencias/familiar"
                + "?throwExceptionOnFailure=false"
            )
            .log(
                "Respuesta banco mock FAMILIAR para "
                + "${header.id_transaccion}: ${body}"
            );
    }
}