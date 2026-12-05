package org.example.studentaffairsmanagementsystem.common;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;

import java.util.Arrays;

@Component
public class SessionAuthentication {
    public static final String ACTOR_KEY = "SAMS_CURRENT_ACTOR";

    public CurrentActor optional(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute(ACTOR_KEY);
        return value instanceof CurrentActor actor ? actor : null;
    }

    public CurrentActor require(HttpServletRequest request) {
        CurrentActor actor = optional(request);
        if (actor == null) {
            throw BusinessException.unauthorized();
        }
        return actor;
    }

    public CurrentActor requireRole(HttpServletRequest request, Role... roles) {
        CurrentActor actor = require(request);
        if (Arrays.stream(roles).noneMatch(role -> role == actor.role())) {
            throw BusinessException.forbidden("当前角色无权执行该操作");
        }
        return actor;
    }

    public void signIn(HttpServletRequest request, CurrentActor actor) {
        HttpSession previous = request.getSession(false);
        if (previous != null) {
            previous.invalidate();
        }
        HttpSession session = request.getSession(true);
        session.setAttribute(ACTOR_KEY, actor);
    }

    public void signOut(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }
}
