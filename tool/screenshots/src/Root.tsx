import React from 'react';
import { AbsoluteFill, Img, Still, staticFile } from 'remotion';
import { loadFont as loadInter } from '@remotion/google-fonts/Inter';
import { loadFont as loadMono } from '@remotion/google-fonts/JetBrainsMono';
import { CopyScreen, ListScreen, OneUIPickerScreen, SCREEN_W } from './Screens';

const { fontFamily: sans } = loadInter('normal', { weights: ['400', '500', '700', '800'], subsets: ['latin'] });
const { fontFamily: mono } = loadMono('normal', { weights: ['400', '500'], subsets: ['latin'] });

const W = 1080;
const H = 1920;

const C = {
  ink: '#07181A',
  teal: '#2DD4BF',
  mint: '#99F6E4',
  violet: '#A78BFA',
  text: '#F2FBFA',
  muted: '#9DBDB8',
};

const Background: React.FC = () => (
  <AbsoluteFill
    style={{
      background: `
        radial-gradient(900px 700px at 85% 8%, rgba(45,212,191,0.28), transparent 60%),
        radial-gradient(800px 800px at 0% 95%, rgba(167,139,250,0.22), transparent 60%),
        linear-gradient(180deg, #0B2326 0%, ${C.ink} 100%)`,
    }}
  >
    {/* faint dot grid */}
    <AbsoluteFill
      style={{
        backgroundImage: 'radial-gradient(rgba(255,255,255,0.07) 1.5px, transparent 1.5px)',
        backgroundSize: '36px 36px',
        maskImage: 'linear-gradient(180deg, black 0%, transparent 55%)',
        WebkitMaskImage: 'linear-gradient(180deg, black 0%, transparent 55%)',
      }}
    />
  </AbsoluteFill>
);

type Shot = string | React.ReactNode;

const Phone: React.FC<{ src: Shot; width: number; style?: React.CSSProperties }> = ({ src, width, style }) => {
  const bezel = Math.round(width * 0.03);
  const screenW = width - bezel * 2;
  const screenH = Math.round((screenW * 2400) / 1080);
  return (
    <div
      style={{
        position: 'absolute',
        width,
        height: screenH + bezel * 2,
        padding: bezel,
        borderRadius: width * 0.13,
        background: 'linear-gradient(160deg, #2A3A3C, #0E1516 40%, #1B2627)',
        boxShadow:
          '0 0 0 2px rgba(255,255,255,0.08), 0 60px 120px rgba(0,0,0,0.55), 0 0 140px rgba(45,212,191,0.18)',
        ...style,
      }}
    >
      {typeof src === 'string' ? (
        <Img
          src={staticFile(src)}
          style={{ width: screenW, height: screenH, borderRadius: width * 0.105, display: 'block' }}
        />
      ) : (
        <div style={{ width: screenW, height: screenH, borderRadius: width * 0.105, overflow: 'hidden' }}>
          <div style={{ transform: `scale(${screenW / SCREEN_W})`, transformOrigin: 'top left' }}>{src}</div>
        </div>
      )}
      {/* camera punch-hole */}
      <div
        style={{
          position: 'absolute',
          top: bezel + screenH * 0.018,
          left: '50%',
          width: width * 0.04,
          height: width * 0.04,
          marginLeft: -(width * 0.02),
          borderRadius: '50%',
          background: '#050808',
        }}
      />
    </div>
  );
};

type Tok = [string, string?];
const Code: React.FC<{ tokens: Tok[] }> = ({ tokens }) => (
  <div
    style={{
      display: 'inline-flex',
      alignItems: 'center',
      gap: 18,
      padding: '20px 30px',
      borderRadius: 22,
      background: 'rgba(255,255,255,0.06)',
      border: '1.5px solid rgba(255,255,255,0.12)',
      fontFamily: mono,
      fontSize: 32,
      color: C.text,
    }}
  >
    <span style={{ color: C.teal }}>›</span>
    <span>
      {tokens.map(([t, color], i) => (
        <span key={i} style={{ color: color ?? C.text }}>
          {t}
        </span>
      ))}
    </span>
  </div>
);

const Kicker: React.FC<{ n: string; label: string }> = ({ n, label }) => (
  <div
    style={{
      fontFamily: mono,
      fontSize: 26,
      letterSpacing: 6,
      color: C.teal,
      textTransform: 'uppercase',
      marginBottom: 28,
    }}
  >
    {n} · {label}
  </div>
);

const Accent: React.FC<{ children: React.ReactNode }> = ({ children }) => (
  <span
    style={{
      background: `linear-gradient(90deg, ${C.teal}, ${C.mint})`,
      WebkitBackgroundClip: 'text',
      backgroundClip: 'text',
      color: 'transparent',
    }}
  >
    {children}
  </span>
);

const Feature: React.FC<{
  n: string;
  label: string;
  title: React.ReactNode;
  sub: string;
  code: Tok[];
  shot: Shot;
  // A second phone, shown side by side with the first.
  shot2?: Shot;
}> = ({ n, label, title, sub, code, shot, shot2 }) => (
  <AbsoluteFill style={{ fontFamily: sans }}>
    <Background />
    <div style={{ position: 'absolute', top: 130, left: 90, right: 90 }}>
      <Kicker n={n} label={label} />
      <div style={{ fontSize: 86, fontWeight: 800, lineHeight: 1.04, letterSpacing: -2.5, color: C.text }}>
        {title}
      </div>
      <div style={{ fontSize: 36, lineHeight: 1.4, color: C.muted, marginTop: 26, maxWidth: 860 }}>{sub}</div>
      <div style={{ marginTop: 40 }}>
        <Code tokens={code} />
      </div>
    </div>
    {shot2 ? (
      <>
        <Phone src={shot} width={500} style={{ left: 50, top: 760, transform: 'rotate(-5deg)' }} />
        <Phone src={shot2} width={500} style={{ right: 70, top: 720, transform: 'rotate(5deg)' }} />
      </>
    ) : (
      <Phone src={shot} width={640} style={{ left: (W - 640) / 2, top: 700 }} />
    )}
  </AbsoluteFill>
);

const kw = C.violet;
const cls = C.teal;
const fn = C.mint;
const punc = '#6F8F8A';

const Pill: React.FC<{ children: React.ReactNode }> = ({ children }) => (
  <div
    style={{
      padding: '16px 28px',
      borderRadius: 999,
      background: 'rgba(45,212,191,0.1)',
      border: '1.5px solid rgba(45,212,191,0.35)',
      color: C.text,
      fontSize: 30,
      fontWeight: 500,
    }}
  >
    {children}
  </div>
);

const Hero: React.FC = () => (
  <AbsoluteFill style={{ fontFamily: sans }}>
    <Background />
    <div style={{ position: 'absolute', top: 150, left: 90, right: 90 }}>
      <div style={{ fontFamily: mono, fontSize: 30, color: C.teal, letterSpacing: 2, marginBottom: 26 }}>
        flutter_ringtone
      </div>
      <div style={{ fontSize: 100, fontWeight: 800, lineHeight: 1.0, letterSpacing: -3.5, color: C.text }}>
        Ringtones for
        <br />
        Flutter, <Accent>done right.</Accent>
      </div>
      <div style={{ fontSize: 38, lineHeight: 1.4, color: C.muted, marginTop: 30, maxWidth: 880 }}>
        Native picker, copy to storage, preview and list for Android apps.
      </div>
      <div style={{ display: 'flex', flexWrap: 'wrap', gap: 16, marginTop: 44 }}>
        <Pill>No permissions</Pill>
        <Pill>No setup</Pill>
        <Pill>Android 7 to 16</Pill>
      </div>
    </div>
    <Phone src={<ListScreen />} width={500} style={{ left: 70, top: 900, transform: 'rotate(-7deg)' }} />
    <Phone src="picker_home.png" width={540} style={{ right: 60, top: 820, transform: 'rotate(6deg)' }} />
  </AbsoluteFill>
);

export const Root: React.FC = () => (
  <>
    <Still id="hero" component={Hero} width={W} height={H} />
    <Still
      id="pick"
      width={W}
      height={H}
      component={() => (
        <Feature
          n="01"
          label="Pick"
          title={
            <>
              The <Accent>native</Accent> picker
            </>
          }
          sub="The system UI your users already know, on Pixel, Samsung and every other phone."
          code={[
            ['await ', kw],
            ['FlutterRingtone', cls],
            ['.', punc],
            ['pick', fn],
            ['()', punc],
          ]}
          shot="picker_home.png"
          shot2={<OneUIPickerScreen />}
        />
      )}
    />
    <Still
      id="copy"
      width={W}
      height={H}
      component={() => (
        <Feature
          n="02"
          label="Copy"
          title={
            <>
              From a URI to a <Accent>real file</Accent>
            </>
          }
          sub="Get uri, title and isDefault, then copy the sound into app storage, off the main thread."
          code={[
            ['FlutterRingtone', cls],
            ['.', punc],
            ['copyToStorage', fn],
            ['(uri)', punc],
          ]}
          shot={<CopyScreen />}
        />
      )}
    />
    <Still
      id="list"
      width={W}
      height={H}
      component={() => (
        <Feature
          n="03"
          label="List & preview"
          title={
            <>
              Build <Accent>your own</Accent> picker
            </>
          }
          sub="Every system sound, de-duplicated and sorted. Preview any of them on the alarm stream."
          code={[
            ['FlutterRingtone', cls],
            ['.', punc],
            ['getRingtones', fn],
            ['()', punc],
          ]}
          shot={<ListScreen />}
        />
      )}
    />
  </>
);
