package com.exam.gateway.service;

import com.exam.gateway.util.NetworkUtils;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;

/**
 * Listens for UDP broadcast probes on port 8888 so Android clients on the same LAN
 * can automatically discover the Gateway URL without typing any IP address.
 */
@Component
public class LanDiscoveryResponder {

    private static final Logger log = LoggerFactory.getLogger(LanDiscoveryResponder.class);
    private static final int DISCOVERY_PORT = 8888;
    private static final String DISCOVER_REQUEST = "DISCOVER_WAYGROUND_GATEWAY";
    private static final String DISCOVER_RESPONSE_PREFIX = "WAYGROUND_GATEWAY|";

    @Value("${server.port:8080}")
    private int serverPort;

    private volatile boolean running = true;
    private DatagramSocket socket;
    private Thread listenerThread;

    @PostConstruct
    public void start() {
        listenerThread = new Thread(this::listenLoop, "lan-discovery-udp");
        listenerThread.setDaemon(true);
        listenerThread.start();
    }

    private void listenLoop() {
        try {
            socket = new DatagramSocket(DISCOVERY_PORT, InetAddress.getByName("0.0.0.0"));
            socket.setBroadcast(true);
            log.info("UDP LAN Auto-Discovery đang lắng nghe trên cổng {}", DISCOVERY_PORT);

            byte[] buffer = new byte[512];
            while (running) {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                socket.receive(packet);

                String msg = new String(packet.getData(), 0, packet.getLength(), StandardCharsets.UTF_8).trim();
                if (DISCOVER_REQUEST.equals(msg)) {
                    String lanIp = NetworkUtils.getLocalLanIpAddress();
                    String reply = DISCOVER_RESPONSE_PREFIX + "http://" + lanIp + ":" + serverPort;
                    byte[] replyBytes = reply.getBytes(StandardCharsets.UTF_8);

                    DatagramPacket responsePacket = new DatagramPacket(
                            replyBytes,
                            replyBytes.length,
                            packet.getAddress(),
                            packet.getPort()
                    );
                    socket.send(responsePacket);
                    log.debug("Đã phản hồi LAN Discovery tới {}:{} -> {}",
                            packet.getAddress().getHostAddress(), packet.getPort(), reply);
                }
            }
        } catch (Exception ex) {
            if (running) {
                log.warn("Không thể chạy UDP LAN Discovery trên cổng {}: {}", DISCOVERY_PORT, ex.getMessage());
            }
        }
    }

    @PreDestroy
    public void stop() {
        running = false;
        if (socket != null && !socket.isClosed()) {
            socket.close();
        }
    }
}
