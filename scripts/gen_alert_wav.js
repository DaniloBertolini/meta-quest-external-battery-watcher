// One-off generator for the alert sounds the user can pick between.
// Produces app/src/main/res/raw/alert_*.wav (mono, 16-bit PCM, 44.1kHz).
//
// Run with: node scripts/gen_alert_wav.js
const fs = require('fs');
const path = require('path');

const SAMPLE_RATE = 44100;
const RAW_DIR = path.join(__dirname, '..', 'app', 'src', 'main', 'res', 'raw');

// `sampleAt(t)` returns the waveform in [-1, 1] for time `t` in seconds.
function writeWav(name, seconds, sampleAt) {
    const numSamples = Math.floor(SAMPLE_RATE * seconds);
    const samples = new Int16Array(numSamples);
    for (let i = 0; i < numSamples; i++) {
        const value = sampleAt(i / SAMPLE_RATE);
        samples[i] = Math.max(-32767, Math.min(32767, Math.round(value * 32767 * 0.9)));
    }

    const dataSize = samples.length * 2;
    const header = Buffer.alloc(44);
    header.write('RIFF', 0);
    header.writeUInt32LE(36 + dataSize, 4);
    header.write('WAVE', 8);
    header.write('fmt ', 12);
    header.writeUInt32LE(16, 16); // PCM chunk size
    header.writeUInt16LE(1, 20); // PCM format
    header.writeUInt16LE(1, 22); // mono
    header.writeUInt32LE(SAMPLE_RATE, 24);
    header.writeUInt32LE(SAMPLE_RATE * 2, 28); // byte rate
    header.writeUInt16LE(2, 32); // block align
    header.writeUInt16LE(16, 34); // bits per sample
    header.write('data', 36);
    header.writeUInt32LE(dataSize, 40);

    const outPath = path.join(RAW_DIR, name + '.wav');
    fs.writeFileSync(outPath, Buffer.concat([header, Buffer.from(samples.buffer)]));
    console.log('Wrote', outPath, '-', seconds + 's');
}

// Short attack/release ramp so beep edges don't click.
function edgeEnvelope(posInBeep, beepDuration, ramp) {
    return Math.min(1, Math.min(posInBeep, beepDuration - posInBeep) / ramp);
}

// 1. Sirene — alternating two-tone, like an ambulance. The original alert:
// loud and unmistakable against game audio, so it stays the default.
writeWav('alert_sirene', 5.0, (t) => {
    const beepDuration = 0.18;
    const cycle = beepDuration + 0.08;
    const posInCycle = t % cycle;
    if (posInCycle >= beepDuration) return 0;

    const freq = Math.floor(t / cycle) % 2 === 0 ? 1500 : 950;
    return Math.sin(2 * Math.PI * freq * t) * edgeEnvelope(posInCycle, beepDuration, 0.01);
});

// 2. Bipes — bursts of three short high beeps with a pause between bursts.
// Reads as "device wants attention" rather than "emergency"; less startling
// than the siren but still cuts through.
writeWav('alert_bipes', 5.0, (t) => {
    const burst = 0.15; // one beep + its gap
    const beepDuration = 0.09;
    const posInBurst = t % burst;
    const beepIndex = Math.floor(t / burst) % 6; // 3 beeps, then 3 slots of silence
    if (beepIndex >= 3 || posInBurst >= beepDuration) return 0;

    return Math.sin(2 * Math.PI * 2000 * t) * edgeEnvelope(posInBurst, beepDuration, 0.008);
});

// 3. Grave — low pulsing horn. Sits under most game audio in frequency
// instead of fighting it, which some people find easier on the ears at volume.
writeWav('alert_grave', 5.0, (t) => {
    const pulse = 0.75;
    const onDuration = 0.5;
    const posInPulse = t % pulse;
    if (posInPulse >= onDuration) return 0;

    // Fundamental plus a fifth and an octave for a fuller, hornier tone.
    const tone = 0.6 * Math.sin(2 * Math.PI * 220 * t)
        + 0.3 * Math.sin(2 * Math.PI * 330 * t)
        + 0.1 * Math.sin(2 * Math.PI * 440 * t);
    return tone * edgeEnvelope(posInPulse, onDuration, 0.02);
});

// 4. Sino — ascending bell arpeggio. The gentle option, for people who don't
// want to be jump-scared mid-game.
writeWav('alert_sino', 5.0, (t) => {
    const noteDuration = 0.45;
    const notes = [523.25, 659.25, 783.99, 1046.5]; // C5 E5 G5 C6
    const noteIndex = Math.floor(t / noteDuration);
    const posInNote = t % noteDuration;

    const freq = notes[noteIndex % notes.length];
    // Bell = inharmonic partials, each decaying faster than the last.
    const decay = Math.exp(-4 * posInNote);
    return (0.6 * Math.sin(2 * Math.PI * freq * posInNote) * decay
        + 0.25 * Math.sin(2 * Math.PI * freq * 2.76 * posInNote) * Math.exp(-8 * posInNote)
        + 0.15 * Math.sin(2 * Math.PI * freq * 5.4 * posInNote) * Math.exp(-14 * posInNote));
});
