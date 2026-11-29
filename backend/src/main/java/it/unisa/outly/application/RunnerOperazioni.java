package it.unisa.outly.application;

import java.util.function.Function;

public interface RunnerOperazioni {
    <T> T esegui(PianoOperazione piano, Function<ContestoOperazione, T> operazione);
}
