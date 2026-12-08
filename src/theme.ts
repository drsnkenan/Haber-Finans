export type Theme = {
  dark: boolean;
  bg: string; surface: string; ink: string; muted: string; body: string;
  line: string; line2: string; seg: string; accent: string; accentBg: string; onAccent: string;
  tint: string; off: string; up: string; down: string;
  warnBg: string; warnInk: string;
};

export const light: Theme = {
  dark: false,
  bg: '#F5F6F8', surface: '#FFFFFF', ink: '#151A22', muted: '#5A6372', body: '#3D4552',
  line: '#E3E6EB', line2: '#D5D9E0', seg: '#E8EBEF', accent: '#0B6E77', accentBg: '#0B6E77', onAccent: '#FFFFFF',
  tint: '#E3F1F2', off: '#B8BFCA', up: '#1B7A3E', down: '#B42318',
  warnBg: '#FFF4E5', warnInk: '#7A4100',
};

export const dark: Theme = {
  dark: true,
  bg: '#0F1318', surface: '#181D24', ink: '#E8ECF1', muted: '#A1AAB8', body: '#C8CED7',
  line: '#2A313B', line2: '#3A434F', seg: '#232A33', accent: '#5CC6CF', accentBg: '#5CC6CF', onAccent: '#0B1216',
  tint: '#163A3F', off: '#4A5260', up: '#6FD69A', down: '#FF8A80',
  warnBg: '#3A2A12', warnInk: '#F2C27E',
};
