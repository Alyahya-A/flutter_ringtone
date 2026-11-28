// Designed app screens for the store images. They are drawn at the
// emulator's 1080x2400 resolution and use real data captured from an
// Android 16 device (sound names, counts, the copied file name).
import React from 'react';
import { loadFont } from '@remotion/google-fonts/Roboto';

const { fontFamily: roboto } = loadFont('normal', { weights: ['400', '500', '700'], subsets: ['latin'] });

export const SCREEN_W = 1080;
export const SCREEN_H = 2400;

// Material 3 light scheme from a teal seed.
const M = {
  bg: '#F4FBF8',
  surface: '#FFFFFF',
  container: '#E9F2EF',
  containerHigh: '#E3ECE9',
  primary: '#006B5F',
  onPrimary: '#FFFFFF',
  primaryContainer: '#A0F2E2',
  onPrimaryContainer: '#00201C',
  secondaryContainer: '#CCE8E2',
  text: '#161D1B',
  muted: '#3F4946',
  outline: '#BEC9C5',
};

const P = {
  back: 'M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z',
  close: 'M19 6.41 17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z',
  search:
    'M15.5 14h-.79l-.28-.27A6.47 6.47 0 0 0 16 9.5 6.5 6.5 0 1 0 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z',
  play: 'M8 5v14l11-7z',
  pause: 'M6 19h4V5H6v14zm8-14v14h4V5h-4z',
  check: 'M9 16.17 4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z',
  chevron: 'M10 6 8.59 7.41 13.17 12l-4.58 4.59L10 18l6-6z',
  note: 'M12 3v10.55A4 4 0 1 0 14 17V7h4V3h-6z',
  checkCircle:
    'M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z',
  file: 'M14 2H6c-1.1 0-2 .9-2 2v16c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V8l-6-6zm2 16H8v-2h8v2zm0-4H8v-2h8v2zm-3-5V3.5L18.5 9H13z',
  volume:
    'M3 9v6h4l5 5V4L7 9H3zm13.5 3A4.5 4.5 0 0 0 14 7.97v8.05c1.48-.73 2.5-2.25 2.5-4.02zM14 3.23v2.06c2.89.86 5 3.54 5 6.71s-2.11 5.85-5 6.71v2.06c4.01-.91 7-4.49 7-8.77s-2.99-7.86-7-8.77z',
};

const Icon: React.FC<{ d: string; size: number; color: string }> = ({ d, size, color }) => (
  <svg width={size} height={size} viewBox="0 0 24 24" style={{ display: 'block', flexShrink: 0 }}>
    <path d={d} fill={color} />
  </svg>
);

const StatusBar: React.FC<{ bg?: string }> = ({ bg = M.bg }) => (
  <div
    style={{
      height: 120,
      background: bg,
      display: 'flex',
      alignItems: 'center',
      justifyContent: 'space-between',
      padding: '0 64px',
      fontSize: 40,
      fontWeight: 500,
      color: M.text,
    }}
  >
    <span>9:41</span>
    <span style={{ display: 'flex', gap: 18, alignItems: 'center' }}>
      <svg width="44" height="34" viewBox="0 0 24 18">
        <path d="M12 18 0 4.5A17 17 0 0 1 24 4.5z" fill={M.text} />
      </svg>
      <svg width="26" height="44" viewBox="0 0 12 20">
        <rect x="3" y="0" width="6" height="2" rx="1" fill={M.text} />
        <rect x="0" y="2" width="12" height="18" rx="2" fill={M.text} />
      </svg>
    </span>
  </div>
);

const GestureBar: React.FC = () => (
  <div style={{ position: 'absolute', bottom: 34, left: '50%', marginLeft: -110, width: 220, height: 12, borderRadius: 6, background: M.text, opacity: 0.85 }} />
);

const Screen: React.FC<{ children: React.ReactNode }> = ({ children }) => (
  <div style={{ width: SCREEN_W, height: SCREEN_H, background: M.bg, fontFamily: roboto, color: M.text, position: 'relative', overflow: 'hidden' }}>
    {children}
    <GestureBar />
  </div>
);

const TopBar: React.FC<{ title: string; leading: string; action?: string }> = ({ title, leading, action }) => (
  <div style={{ height: 170, display: 'flex', alignItems: 'center', padding: '0 36px', gap: 36 }}>
    <div style={{ width: 110, height: 110, display: 'grid', placeItems: 'center' }}>
      <Icon d={leading} size={66} color={M.text} />
    </div>
    <div style={{ flex: 1, fontSize: 58, fontWeight: 400 }}>{title}</div>
    {action && <div style={{ fontSize: 44, fontWeight: 500, color: M.primary, padding: '0 28px' }}>{action}</div>}
  </div>
);

// Soft gradient tile, like the artwork in Android 16's sound picker.
const Art: React.FC<{ size: number; radius: number; from: string; to: string; children?: React.ReactNode }> = ({ size, radius, from, to, children }) => (
  <div style={{ width: size, height: size, borderRadius: radius, background: `linear-gradient(160deg, ${from}, ${to})`, display: 'grid', placeItems: 'center', flexShrink: 0 }}>
    {children}
  </div>
);

const Bars: React.FC<{ color: string; heights: number[]; w?: number }> = ({ color, heights, w = 12 }) => (
  <div style={{ display: 'flex', alignItems: 'flex-end', gap: 8, height: Math.max(...heights) }}>
    {heights.map((h, i) => (
      <div key={i} style={{ width: w, height: h, borderRadius: w / 2, background: color }} />
    ))}
  </div>
);

const Chip: React.FC<{ label: string; selected?: boolean }> = ({ label, selected }) => (
  <div
    style={{
      display: 'flex',
      alignItems: 'center',
      gap: 14,
      height: 96,
      padding: selected ? '0 36px 0 26px' : '0 36px',
      borderRadius: 24,
      fontSize: 40,
      fontWeight: 500,
      background: selected ? M.secondaryContainer : 'transparent',
      border: selected ? 'none' : `3px solid ${M.outline}`,
      color: M.text,
    }}
  >
    {selected && <Icon d={P.check} size={46} color={M.text} />}
    {label}
  </div>
);

const Radio: React.FC<{ on?: boolean }> = ({ on }) => (
  <div style={{ width: 56, height: 56, borderRadius: '50%', border: `6px solid ${on ? M.primary : M.muted}`, display: 'grid', placeItems: 'center', flexShrink: 0 }}>
    {on && <div style={{ width: 26, height: 26, borderRadius: '50%', background: M.primary }} />}
  </div>
);

// Custom sound picker built on getRingtones() + playPreview().
export const ListScreen: React.FC = () => {
  const rows = ['Andromeda', 'Aquila', 'Argo Navis', 'Argon', 'Atria', 'Backroad', 'Barium', 'Beat Plucker', 'BeeBeep Alarm'];
  const playing = 'Argon';
  return (
    <Screen>
      <StatusBar />
      <TopBar title="Alarm sound" leading={P.back} />
      <div style={{ padding: '0 48px' }}>
        <div style={{ height: 140, borderRadius: 70, background: M.containerHigh, display: 'flex', alignItems: 'center', gap: 32, padding: '0 48px', fontSize: 44, color: M.muted }}>
          <Icon d={P.search} size={60} color={M.muted} />
          Search 115 sounds
        </div>
        <div style={{ display: 'flex', gap: 22, marginTop: 44 }}>
          <Chip label="Alarms" selected />
          <Chip label="Ringtones" selected />
          <Chip label="Notifications" />
        </div>
        <div style={{ fontSize: 38, fontWeight: 500, color: M.primary, margin: '56px 0 18px 12px' }}>A to B</div>
      </div>
      <div style={{ padding: '0 24px' }}>
        {rows.map((t) => {
          const on = t === playing;
          return (
            <div
              key={t}
              style={{
                height: 176,
                display: 'flex',
                alignItems: 'center',
                gap: 40,
                padding: '0 40px 0 24px',
                borderRadius: 44,
                background: on ? M.primaryContainer : 'transparent',
              }}
            >
              <div style={{ width: 112, height: 112, borderRadius: 56, background: on ? M.primary : M.container, display: 'grid', placeItems: 'center' }}>
                {on ? <Bars color={M.onPrimary} heights={[28, 50, 36, 56]} w={10} /> : <Icon d={P.play} size={56} color={M.primary} />}
              </div>
              <div style={{ flex: 1 }}>
                <div style={{ fontSize: 46, fontWeight: on ? 500 : 400, color: on ? M.onPrimaryContainer : M.text }}>{t}</div>
                {on && <div style={{ fontSize: 36, color: M.onPrimaryContainer, opacity: 0.75, marginTop: 6 }}>Playing preview on alarm volume</div>}
              </div>
              <Radio on={on} />
            </div>
          );
        })}
      </div>
      <div style={{ position: 'absolute', left: 48, right: 48, bottom: 330, height: 150, borderRadius: 75, background: M.primary, color: M.onPrimary, display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 24, fontSize: 46, fontWeight: 500, boxShadow: '0 10px 30px rgba(0,60,52,0.25)' }}>
        <Icon d={P.check} size={56} color={M.onPrimary} />
        Use Argon
      </div>
    </Screen>
  );
};

// Samsung One UI 8 (dark) system sound picker, as FlutterRingtone.pick()
// opens it on a Galaxy phone. Redrawn from a device capture with a clean
// status bar and one sound selected.
const S = {
  bg: '#000000',
  card: '#1C1C1E',
  title: '#E6EDEE',
  text: '#F4F4F4',
  muted: '#A9A9AD',
  section: '#CFC6AC',
  divider: '#3A3A3C',
  radio: '#8E8E93',
  accent: '#3E91FF',
  bar: '#2A2A2C',
};

const OneUIStatusBar: React.FC = () => (
  <div
    style={{
      height: 110,
      display: 'flex',
      alignItems: 'center',
      justifyContent: 'space-between',
      padding: '14px 64px 0',
      fontSize: 42,
      fontWeight: 600,
      color: S.text,
    }}
  >
    <span>9:41</span>
    <span style={{ display: 'flex', gap: 20, alignItems: 'center' }}>
      {/* Wi-Fi */}
      <svg width="46" height="36" viewBox="0 0 24 18">
        <path d="M12 18 0 4.5A17 17 0 0 1 24 4.5z" fill={S.text} />
      </svg>
      {/* signal */}
      <svg width="40" height="36" viewBox="0 0 20 18">
        <rect x="0" y="12" width="3.5" height="6" rx="1" fill={S.text} />
        <rect x="5.5" y="8" width="3.5" height="10" rx="1" fill={S.text} />
        <rect x="11" y="4" width="3.5" height="14" rx="1" fill={S.text} />
        <rect x="16.5" y="0" width="3.5" height="18" rx="1" fill={S.text} />
      </svg>
      {/* battery, One UI style pill with level */}
      <span
        style={{
          display: 'inline-flex',
          alignItems: 'center',
          justifyContent: 'center',
          minWidth: 82,
          height: 44,
          borderRadius: 22,
          background: S.text,
          color: '#000',
          fontSize: 30,
          fontWeight: 700,
        }}
      >
        100
      </span>
    </span>
  </div>
);

const OneUIRadio: React.FC<{ on?: boolean }> = ({ on }) => (
  <div
    style={{
      width: 62,
      height: 62,
      borderRadius: '50%',
      border: `5px solid ${on ? S.accent : S.radio}`,
      display: 'grid',
      placeItems: 'center',
      flexShrink: 0,
    }}
  >
    {on && <div style={{ width: 34, height: 34, borderRadius: '50%', background: S.accent }} />}
  </div>
);

const OneUIRow: React.FC<{ title: string; sub?: string; on?: boolean; divider?: boolean }> = ({ title, sub, on, divider }) => (
  <div style={{ display: 'flex', alignItems: 'center', gap: 56, padding: '0 60px 0 66px', height: sub ? 190 : 160, position: 'relative' }}>
    <OneUIRadio on={on} />
    <div>
      <div style={{ fontSize: 50, fontWeight: 500, color: S.text }}>{title}</div>
      {sub && <div style={{ fontSize: 38, color: on ? S.accent : S.muted, marginTop: 8 }}>{sub}</div>}
    </div>
    {divider && <div style={{ position: 'absolute', left: 184, right: 50, bottom: 0, height: 2, background: S.divider }} />}
  </div>
);

export const OneUIPickerScreen: React.FC = () => {
  const sounds = ['Asteroid', 'Astro', 'Atomic Bell', 'Aurora', 'Baby Bear', 'Birdsong Flow'];
  const selected = 'Atomic Bell';
  return (
    <div style={{ width: SCREEN_W, height: SCREEN_H, background: S.bg, fontFamily: roboto, position: 'relative', overflow: 'hidden' }}>
      <OneUIStatusBar />
      <div style={{ textAlign: 'center', fontSize: 104, fontWeight: 500, letterSpacing: -1, color: S.title, marginTop: 250 }}>
        Choose a sound
      </div>
      <div style={{ height: 150, display: 'flex', alignItems: 'center', padding: '0 70px', marginTop: 210 }}>
        <svg width="40" height="64" viewBox="0 0 10 16">
          <path d="M8.5 1 1.5 8l7 7" stroke={S.text} strokeWidth="1.6" fill="none" strokeLinecap="round" strokeLinejoin="round" />
        </svg>
      </div>
      <div style={{ margin: '20px 28px 0', background: S.card, borderRadius: 64, overflow: 'hidden' }}>
        <OneUIRow title="Default ringtone" sub="Galaxy Bells" />
      </div>
      <div style={{ fontSize: 40, fontWeight: 600, color: S.section, margin: '70px 0 34px 78px' }}>Galaxy</div>
      <div style={{ margin: '0 28px', background: S.card, borderRadius: 64, overflow: 'hidden', paddingTop: 12 }}>
        {sounds.map((t, i) => (
          <OneUIRow key={t} title={t} on={t === selected} sub={t === selected ? 'Playing' : undefined} divider={i < sounds.length - 1} />
        ))}
      </div>
      {/* volume bar */}
      <div
        style={{
          position: 'absolute',
          left: 28,
          right: 28,
          bottom: 96,
          height: 196,
          borderRadius: 98,
          background: S.bar,
          display: 'flex',
          alignItems: 'center',
          gap: 52,
          padding: '0 76px',
          boxShadow: '0 -30px 60px rgba(0,0,0,0.7)',
        }}
      >
        <Icon d={P.volume} size={70} color={S.text} />
        <div style={{ flex: 1, height: 38, borderRadius: 19, background: '#46464A', position: 'relative' }}>
          <div style={{ width: '62%', height: 38, borderRadius: 19, background: S.accent }} />
          <div style={{ position: 'absolute', left: 'calc(62% - 36px)', top: -17, width: 72, height: 72, borderRadius: 36, background: '#FFFFFF', boxShadow: '0 2px 8px rgba(0,0,0,0.5)' }} />
        </div>
      </div>
      <div style={{ position: 'absolute', bottom: 34, left: '50%', marginLeft: -130, width: 260, height: 12, borderRadius: 6, background: '#F4F4F4', opacity: 0.85 }} />
    </div>
  );
};

const Card: React.FC<{ children: React.ReactNode; style?: React.CSSProperties }> = ({ children, style }) => (
  <div style={{ background: M.surface, borderRadius: 52, padding: 48, boxShadow: '0 2px 6px rgba(0,40,34,0.06)', ...style }}>{children}</div>
);

const Label: React.FC<{ children: React.ReactNode }> = ({ children }) => (
  <div style={{ fontSize: 38, fontWeight: 500, color: M.primary, margin: '0 0 22px 16px' }}>{children}</div>
);

// Alarm editor: picked sound (pick), preview, and the copied file (copyToStorage).
export const CopyScreen: React.FC = () => {
  const days = ['M', 'T', 'W', 'T', 'F', 'S', 'S'];
  const on = [true, true, true, true, true, false, false];
  return (
    <Screen>
      <StatusBar />
      <TopBar title="Edit alarm" leading={P.close} action="Save" />
      <div style={{ padding: '10px 48px 0' }}>
        <div style={{ textAlign: 'center', fontSize: 230, fontWeight: 400, letterSpacing: -4, lineHeight: 1 }}>
          7:30 <span style={{ fontSize: 80, color: M.muted, letterSpacing: 0 }}>AM</span>
        </div>
        <div style={{ display: 'flex', justifyContent: 'center', gap: 22, margin: '56px 0 64px' }}>
          {days.map((d, i) => (
            <div key={i} style={{ width: 104, height: 104, borderRadius: 52, display: 'grid', placeItems: 'center', fontSize: 40, fontWeight: 500, background: on[i] ? M.primary : M.containerHigh, color: on[i] ? M.onPrimary : M.muted }}>
              {d}
            </div>
          ))}
        </div>

        <Label>Sound</Label>
        <Card>
          <div style={{ display: 'flex', alignItems: 'center', gap: 40 }}>
            <Art size={190} radius={56} from="#C3D5A6" to="#6F7095">
              <Icon d={P.note} size={84} color="rgba(255,255,255,0.9)" />
            </Art>
            <div style={{ flex: 1 }}>
              <div style={{ fontSize: 54, fontWeight: 500 }}>Flutey Phone</div>
              <div style={{ fontSize: 38, color: M.muted, marginTop: 10 }}>Device default ringtone</div>
            </div>
            <Icon d={P.chevron} size={70} color={M.muted} />
          </div>
          <div style={{ display: 'flex', alignItems: 'center', gap: 36, marginTop: 52 }}>
            <div style={{ width: 128, height: 128, borderRadius: 64, background: M.primary, display: 'grid', placeItems: 'center' }}>
              <Icon d={P.pause} size={64} color={M.onPrimary} />
            </div>
            <div style={{ flex: 1 }}>
              <div style={{ height: 14, borderRadius: 7, background: M.containerHigh }}>
                <div style={{ width: '42%', height: 14, borderRadius: 7, background: M.primary }} />
              </div>
              <div style={{ display: 'flex', alignItems: 'center', gap: 14, marginTop: 22, fontSize: 34, color: M.muted }}>
                <Icon d={P.volume} size={42} color={M.muted} />
                Previewing on alarm volume
              </div>
            </div>
          </div>
        </Card>

        <div style={{ height: 56 }} />
        <Label>Saved on this device</Label>
        <Card style={{ display: 'flex', alignItems: 'center', gap: 40 }}>
          <div style={{ width: 128, height: 128, borderRadius: 40, background: M.secondaryContainer, display: 'grid', placeItems: 'center' }}>
            <Icon d={P.file} size={66} color={M.primary} />
          </div>
          <div style={{ flex: 1 }}>
            <div style={{ fontSize: 48, fontWeight: 500 }}>alarm.ogg</div>
            <div style={{ fontSize: 36, color: M.muted, marginTop: 10 }}>files/ringtones · works offline</div>
          </div>
          <Icon d={P.checkCircle} size={76} color={M.primary} />
        </Card>

        <div style={{ marginTop: 64, height: 150, borderRadius: 75, background: M.secondaryContainer, color: M.onPrimaryContainer, display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 24, fontSize: 44, fontWeight: 500 }}>
          <Icon d={P.note} size={54} color={M.onPrimaryContainer} />
          Choose another sound
        </div>
      </div>
    </Screen>
  );
};
