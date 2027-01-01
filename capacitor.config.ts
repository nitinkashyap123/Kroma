import type { CapacitorConfig } from '@capacitor/cli';

const config: CapacitorConfig = {
  appId: 'com.kroma.studio',
  appName: 'Kroma',
  webDir: 'dist',
  backgroundColor: '#0D0F14',
  android: {
    allowMixedContent: true,
    backgroundColor: '#0D0F14',
    webContentsDebuggingEnabled: false,
  },
};

export default config;
