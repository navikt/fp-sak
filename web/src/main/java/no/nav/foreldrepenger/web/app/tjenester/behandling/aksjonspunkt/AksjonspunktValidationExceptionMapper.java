package no.nav.foreldrepenger.web.app.tjenester.behandling.aksjonspunkt;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ElementKind;
import jakarta.validation.Path;

import no.nav.foreldrepenger.behandling.aksjonspunkt.BekreftetAksjonspunktDto;
import no.nav.vedtak.feil.FeltFeilDto;
import no.nav.vedtak.server.rest.ValidationExceptionMapper;

/**
 * Feil i et bekreftet aksjonspunkt får sti relativt til aksjonspunktet og aksjonspunktkoden som kode, slik at klienten
 * kan vise feilen på feltet i riktig panel.
 */
public class AksjonspunktValidationExceptionMapper extends ValidationExceptionMapper {

    private static final String BEKREFTEDE_AKSJONSPUNKTER = "bekreftedeAksjonspunktDtoer";

    @Override
    protected FeltFeilDto tilFeltFeil(ConstraintViolation<?> violation) {
        return feltFeilIBekreftetAksjonspunkt(violation).orElseGet(() -> super.tilFeltFeil(violation));
    }

    private static Optional<FeltFeilDto> feltFeilIBekreftetAksjonspunkt(ConstraintViolation<?> violation) {
        var noder = noder(violation.getPropertyPath());
        var listeNode = IntStream.range(0, noder.size() - 1)
            .filter(i -> BEKREFTEDE_AKSJONSPUNKTER.equals(noder.get(i).getName()))
            .findFirst();
        if (listeNode.isEmpty()) {
            return Optional.empty();
        }
        var noderIAksjonspunkt = noder.subList(listeNode.getAsInt() + 1, noder.size());
        var indeks = noderIAksjonspunkt.getFirst().getIndex();
        if (indeks == null) {
            return Optional.empty();
        }
        return bekreftedeAksjonspunkter(violation, noder).filter(aksjonspunkter -> indeks < aksjonspunkter.size())
            .map(aksjonspunkter -> aksjonspunkter.get(indeks))
            .map(aksjonspunkt -> new FeltFeilDto(sti(noderIAksjonspunkt), violation.getMessage(),
                aksjonspunkt.getAksjonspunktDefinisjon().getKode()));
    }

    private static Optional<List<BekreftetAksjonspunktDto>> bekreftedeAksjonspunkter(ConstraintViolation<?> violation, List<Path.Node> noder) {
        var parametre = violation.getExecutableParameters();
        if (parametre == null) {
            return Optional.empty();
        }
        return noder.stream()
            .filter(n -> n.getKind() == ElementKind.PARAMETER)
            .map(n -> n.as(Path.ParameterNode.class).getParameterIndex())
            .filter(i -> i < parametre.length)
            .map(i -> parametre[i])
            .filter(BekreftedeAksjonspunkterDto.class::isInstance)
            .map(BekreftedeAksjonspunkterDto.class::cast)
            .filter(dto -> dto.getBekreftedeAksjonspunktDtoer() != null)
            .<List<BekreftetAksjonspunktDto>>map(dto -> new ArrayList<>(dto.getBekreftedeAksjonspunktDtoer()))
            .findFirst();
    }
}
