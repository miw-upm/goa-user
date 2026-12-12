package es.upm.api.configurations;

import es.upm.miw.device.DeviceInfo;
import es.upm.miw.device.DeviceInfoResolver;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.InteractiveAuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Log4j2
public class LoginSuccessListener {
    private final HttpServletRequest request;

    @EventListener
    public void onLogin(InteractiveAuthenticationSuccessEvent event) {
        if (!(event.getAuthentication().getPrincipal() instanceof AuthUser user)) {
            return;
        }
        try {
            DeviceInfo device = DeviceInfoResolver.resolve(this.request);
            log.info("Login correcto: userId={}, nombre={}, roles={}, ip={}, dispositivo={}, sistema={}, navegador={}",
                    user.getId(), user.getFirstName(), user.getAuthorities(), device.getIpAddress(),
                    device.getDeviceType(), device.getOperatingSystem(), device.getBrowser());
        } catch (RuntimeException exception) {
            log.warn("Login correcto: userId={}, roles={}, datos del dispositivo no disponibles",
                    user.getId(), user.getAuthorities());
        }
    }
}
