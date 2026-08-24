package py.edu.sipap.config;

import org.apache.activemq.artemis.jms.client.ActiveMQConnectionFactory;
import org.apache.camel.CamelContext;
import org.apache.camel.component.jms.JmsComponent;

public class ArtemisConfig {

    public static void configurar(CamelContext context) throws Exception {

        ActiveMQConnectionFactory connectionFactory =
            new ActiveMQConnectionFactory(
                "tcp://localhost:61616"
            );

        connectionFactory.setUser("admin");
        connectionFactory.setPassword("admin");

        JmsComponent jmsComponent =
            JmsComponent.jmsComponentAutoAcknowledge(
                connectionFactory
            );

        jmsComponent.setTestConnectionOnStartup(true);

        context.addComponent(
            "jms",
            jmsComponent
        );

        System.out.println(
            "Conexion JMS con ActiveMQ Artemis configurada"
        );
    }
}