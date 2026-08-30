// One-off generator for a long, distinct alarm-style alert sound.
// Produces app/src/main/res/raw/bobovr_alert.wav (mono, 16-bit PCM, 44.1kHz).
const fs = require('fs');
const path = require('path');

const SAMPLE_RATE = 44100;
const totalSeconds = 4.5;
const numSamples = Math.floor(SAMPLE_RATE * totalSeconds);
const samples = new Int16Array(numSamples);

// Alternating two-tone siren (like an ambulance), loud and unmistakable from
// a normal notification "ding". Beeps with short silence gaps so it stays
// noticeable instead of blending into background game audio.
const beepDuration = 0.18; // seconds
const gapDuration = 0.08; // seconds
const cycle = beepDuration + gapDuration;
const freqHigh = 1500;
const freqLow = 950;

for (let i = 0; i < numSamples; i++) {
    const t = i / SAMPLE_RATE;
    const posInCycle = t % cycle;
    const cycleIndex = Math.floor(t / cycle);

    let value = 0;
    if (posInCycle < beepDuration) {
        const freq = (cycleIndex % 2 === 0) ? freqHigh : freqLow;
        // Short attack/release envelope to avoid clicks at beep edges.
        const envelopeAttack = Math.min(1, posInCycle / 0.01);
        const envelopeRelease = Math.min(1, (beepDuration - posInCycle) / 0.01);
        const envelope = Math.min(envelopeAttack, envelopeRelease);
        value = Math.sin(2 * Math.PI * freq * t) * envelope;
    }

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

const dataBuffer = Buffer.from(samples.buffer);
const outPath = path.join(__dirname, '..', 'app', 'src', 'main', 'res', 'raw', 'bobovr_alert.wav');
fs.writeFileSync(outPath, Buffer.concat([header, dataBuffer]));
console.log('Wrote', outPath, 'duration', totalSeconds, 's');
