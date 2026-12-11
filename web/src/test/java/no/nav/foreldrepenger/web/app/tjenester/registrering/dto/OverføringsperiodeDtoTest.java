package no.nav.foreldrepenger.web.app.tjenester.registrering.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.Validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import no.nav.foreldrepenger.behandlingslager.behandling.ytelsefordeling.årsak.OverføringÅrsak;

class OverføringsperiodeDtoTest {

    private static final jakarta.validation.Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    private static OverføringsperiodeDto gradert(OverføringÅrsak årsak) {
        var dto = new OverføringsperiodeDto();
        dto.setPeriodeFom(LocalDate.now());
        dto.setPeriodeTom(LocalDate.now().plusWeeks(2));
        dto.setOverforingArsak(årsak);
        dto.setSkalGraderes(true);
        dto.setProsentandelArbeid(BigDecimal.valueOf(50));
        dto.setErArbeidstaker(true);
        return dto;
    }

    @ParameterizedTest
    @EnumSource(value = OverføringÅrsak.class, names = "UDEFINERT", mode = EnumSource.Mode.EXCLUDE)
    void gyldig_gradering_for_alle_overføringsårsaker(OverføringÅrsak årsak) {
        assertThat(VALIDATOR.validate(gradert(årsak))).isEmpty();
    }

    @Test
    void gradering_uten_aktivitet_er_ugyldig() {
        var dto = gradert(OverføringÅrsak.SYKDOM_ANNEN_FORELDER);
        dto.setErArbeidstaker(false);
        assertThat(VALIDATOR.validate(dto)).isNotEmpty();
    }

    @Test
    void gradering_uten_prosent_er_ugyldig() {
        var dto = gradert(OverføringÅrsak.SYKDOM_ANNEN_FORELDER);
        dto.setProsentandelArbeid(null);
        assertThat(VALIDATOR.validate(dto)).isNotEmpty();
    }
}
