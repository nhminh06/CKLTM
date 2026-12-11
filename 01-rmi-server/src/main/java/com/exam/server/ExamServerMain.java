package com.exam.server;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;

public class ExamServerMain {

    private static final String SERVICE_NAME = "ExamRmiService";

    public static void main(String[] args) {
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
        System.setErr(new PrintStream(System.err, true, StandardCharsets.UTF_8));

        try {
            Properties config = loadConfig();
            String serverIp = config.getProperty("server.ip", "127.0.0.1").trim();
            int registryPort = Integer.parseInt(config.getProperty("registry.port", "1099").trim());
            int objectPort = Integer.parseInt(config.getProperty("object.port", "1100").trim());
            String dbUrl = config.getProperty("db.url").trim();
            String dbUser = config.getProperty("db.user", "root").trim();
            String dbPassword = config.getProperty("db.password", "");

            // Must be set BEFORE creating the RMI registry so remote stubs embed the LAN IP.
            System.setProperty("java.rmi.server.hostname", serverIp);

            DatabaseInitializer.initialize(dbUrl, dbUser, dbPassword);

            ExamRmiServiceImpl service = new ExamRmiServiceImpl(objectPort, dbUrl, dbUser, dbPassword);
            Registry registry = LocateRegistry.createRegistry(registryPort);
            registry.rebind(SERVICE_NAME, service);

            System.out.println("====================================================================");
            System.out.println("  WAYGROUND RMI SERVER - DANG CHAY (READY)");
            System.out.println("====================================================================");
            System.out.println("  Server IP     : " + serverIp);
            System.out.println("  Registry Port : " + registryPort);
            System.out.println("  Object Port   : " + objectPort + " (Co dinh qua UnicastRemoteObject)");
            System.out.println("  Service URI   : rmi://" + serverIp + ":" + registryPort + "/" + SERVICE_NAME);
            System.out.println("====================================================================");
            System.out.println("  Nhan Ctrl+C de dung RMI Server.");

            // Keep main thread alive so mvn exec:java does not tear down the RMI Registry.
            new CountDownLatch(1).await();
        } catch (Exception e) {
            System.err.println("[ERROR] Không thể khởi động RMI Server: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }

    private static Properties loadConfig() throws IOException {
        Properties props = new Properties();
        Path externalPath = Paths.get("config.properties");
        if (Files.exists(externalPath)) {
            try (InputStream in = Files.newInputStream(externalPath)) {
                props.load(new InputStreamReader(in, StandardCharsets.UTF_8));
                return props;
            }
        }
        try (InputStream in = ExamServerMain.class.getClassLoader().getResourceAsStream("config.properties")) {
            if (in == null) {
                throw new IOException("Không tìm thấy config.properties");
            }
            props.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            return props;
        }
    }
}
