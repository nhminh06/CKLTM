package com.exam.gateway.service;

import com.exam.rmi.ExamRmiService;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.MalformedURLException;
import java.rmi.Naming;
import java.rmi.NotBoundException;
import java.rmi.RemoteException;

/**
 * Fault-tolerant RMI Client Manager that automatically re-runs Naming.lookup(...)
 * whenever a RemoteException occurs.
 */
@Service
public class RmiClientManager {

    private static final Logger log = LoggerFactory.getLogger(RmiClientManager.class);
    private static final String SERVICE_NAME = "ExamRmiService";

    @Value("${rmi.server.ip:127.0.0.1}")
    private String rmiServerIp;

    @Value("${rmi.server.port:1099}")
    private int rmiServerPort;

    private volatile ExamRmiService stub;

    @PostConstruct
    public void init() {
        try {
            reconnect();
        } catch (Exception ex) {
            log.warn("Chưa kết nối được RMI Server lúc khởi động ({}). Sẽ tự động thử lại khi có request.", ex.getMessage());
        }
    }

    public String getRmiServerIp() {
        return rmiServerIp;
    }

    public String getRmiUri() {
        return "rmi://" + rmiServerIp + ":" + rmiServerPort + "/" + SERVICE_NAME;
    }

    public <T> T execute(RmiCall<T> call) throws RemoteException {
        ExamRmiService current = getOrConnect();
        try {
            return call.invoke(current);
        } catch (RemoteException ex) {
            log.warn("Lỗi RMI ({}). Đang thực hiện Naming.lookup lại tới {}...", ex.getMessage(), getRmiUri());
            invalidateStub();
            ExamRmiService refreshed = reconnect();
            return call.invoke(refreshed);
        }
    }

    public boolean ping() {
        try {
            return Boolean.TRUE.equals(execute(ExamRmiService::ping));
        } catch (Exception ex) {
            return false;
        }
    }

    private ExamRmiService getOrConnect() throws RemoteException {
        ExamRmiService current = this.stub;
        if (current != null) {
            return current;
        }
        return reconnect();
    }

    private synchronized ExamRmiService reconnect() throws RemoteException {
        String uri = getRmiUri();
        try {
            ExamRmiService lookedUp = (ExamRmiService) Naming.lookup(uri);
            this.stub = lookedUp;
            log.info("Đã kết nối thành công tới RMI Server tại {}", uri);
            return lookedUp;
        } catch (NotBoundException | MalformedURLException ex) {
            this.stub = null;
            throw new RemoteException("Không tìm thấy service RMI tại " + uri, ex);
        } catch (RemoteException ex) {
            this.stub = null;
            throw ex;
        }
    }

    private synchronized void invalidateStub() {
        this.stub = null;
    }

    @FunctionalInterface
    public interface RmiCall<T> {
        T invoke(ExamRmiService service) throws RemoteException;
    }
}
