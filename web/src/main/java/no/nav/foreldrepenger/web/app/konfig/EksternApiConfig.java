package no.nav.foreldrepenger.web.app.konfig;

import java.util.HashSet;
import java.util.Set;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;

import no.nav.foreldrepenger.web.app.tjenester.vedtak.ytelseinfo.EksternDelingYtelseInfoRestTjeneste;
import no.nav.foreldrepenger.web.server.abac.EksternPipRestTjeneste;
import no.nav.vedtak.server.rest.AuthenticationFilter;
import no.nav.vedtak.server.rest.FpRestJacksonFeature;

@ApplicationPath(EksternApiConfig.API_URI)
public class EksternApiConfig extends Application {

    public static final String API_URI = "/ekstern/api";

    @Override
    public Set<Class<?>> getClasses() {
        var classes = new HashSet<>(getEksternalApplicationClasses());
        classes.add(AuthenticationFilter.class);
        classes.add(FpRestJacksonFeature.class);
        return Set.copyOf(classes);
    }

    private Set<Class<?>> getEksternalApplicationClasses() {
        // eksponert grensesnitt
        return Set.of(EksternDelingYtelseInfoRestTjeneste.class, EksternPipRestTjeneste.class);
    }

}
