package com.exam.rmi;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class SessionStatusDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private SessionDTO session;
    private List<ParticipantDTO> participants;

    public SessionStatusDTO() {
        this.participants = new ArrayList<>();
    }

    public SessionStatusDTO(SessionDTO session, List<ParticipantDTO> participants) {
        this.session = session;
        this.participants = participants != null ? new ArrayList<>(participants) : new ArrayList<>();
    }

    public SessionDTO getSession() { return session; }
    public void setSession(SessionDTO session) { this.session = session; }

    public List<ParticipantDTO> getParticipants() { return participants; }
    public void setParticipants(List<ParticipantDTO> participants) { this.participants = participants != null ? new ArrayList<>(participants) : new ArrayList<>(); }
}
