package no.nav.foreldrepenger.web.app.tjenester.behandling.aksjonspunkt;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.Validation;

import org.junit.jupiter.api.Test;

import no.nav.foreldrepenger.behandlingslager.behandling.innsyn.InnsynResultatType;
import no.nav.foreldrepenger.web.app.tjenester.behandling.innsyn.aksjonspunkt.VurderInnsynDto;
import no.nav.vedtak.feil.FeilDto;
import no.nav.vedtak.feil.FeltFeilDto;

class AksjonspunktValidationExceptionMapperTest {

    static class Ressurs {
        public void bekreft(@Valid BekreftedeAksjonspunkterDto dto) {
            // Bare for metodevalidering
        }
    }

    @Test
    void skal_gi_feltfeil_med_sti_relativt_til_aksjonspunktet_og_aksjonspunktkode() throws NoSuchMethodException {
        var utenMottattDato = new VurderInnsynDto("Begrunnelse", InnsynResultatType.INNVILGET, null, false, List.of(), null);
        var dto = BekreftedeAksjonspunkterDto.lagDto(UUID.randomUUID(), null, List.of(utenMottattDato));
        var metode = Ressurs.class.getMethod("bekreft", BekreftedeAksjonspunkterDto.class);

        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var violations = factory.getValidator().forExecutables().validateParameters(new Ressurs(), metode, new Object[]{dto});
            try (var respons = new AksjonspunktValidationExceptionMapper().toResponse(new ConstraintViolationException(violations))) {
                var feilDto = (FeilDto) respons.getEntity();

                assertThat(feilDto.feltFeil()).containsExactlyInAnyOrder(new FeltFeilDto("mottattDato", "Feltet må fylles ut", "5037"),
                    new FeltFeilDto("behandlingVersjon", "Feltet må fylles ut"));
            }
        }
    }
}
