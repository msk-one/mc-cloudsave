import path from 'node:path';
import { fileURLToPath } from 'node:url';

import { app, BrowserWindow, Menu, nativeImage, session, shell, Tray } from 'electron';

const EXTERNAL_URL_ALLOWLIST = new Set([
  'login.microsoftonline.com',
  'dev.overwolf.com'
]);
const moduleDirectory = path.dirname(fileURLToPath(import.meta.url));

export class WindowManager {
  private desktopWindow: BrowserWindow | null = null;
  private tray: Tray | null = null;
  private keepInTray = false;
  private quitting = false;

  public createDesktopWindow(showDevTools: boolean): BrowserWindow {
    this.installSecurityPolicy();
    this.desktopWindow = new BrowserWindow({
      width: 1180,
      height: 820,
      minWidth: 900,
      minHeight: 620,
      show: false,
      webPreferences: {
        contextIsolation: true,
        nodeIntegration: false,
        sandbox: true,
        webSecurity: true,
        allowRunningInsecureContent: false,
        preload: path.join(moduleDirectory, '../../preload/index.cjs'),
        devTools: showDevTools
      }
    });

    this.desktopWindow.on('ready-to-show', () => this.desktopWindow?.show());
    this.desktopWindow.on('close', (event) => {
      if (this.keepInTray && !this.quitting) {
        event.preventDefault();
        this.desktopWindow?.hide();
      }
    });
    this.desktopWindow.webContents.setWindowOpenHandler(({ url }) => {
      if (isAllowedExternalUrl(url)) void shell.openExternal(url);
      return { action: 'deny' };
    });
    this.desktopWindow.webContents.on('will-navigate', (event, url) => {
      const developmentOrigin = process.env.VITE_DEV_SERVER_URL;
      if (!developmentOrigin || !url.startsWith(developmentOrigin)) event.preventDefault();
    });

    if (process.env.VITE_DEV_SERVER_URL) {
      void this.desktopWindow.loadURL(process.env.VITE_DEV_SERVER_URL);
    } else {
      void this.desktopWindow.loadFile(path.join(moduleDirectory, '../../renderer/index.html'));
    }
    return this.desktopWindow;
  }

  public getDesktopWindow(): BrowserWindow | null {
    return this.desktopWindow;
  }

  public configureTray(enabled: boolean): void {
    this.keepInTray = enabled;
    if (!enabled) {
      this.tray?.destroy();
      this.tray = null;
      return;
    }
    if (this.tray) return;
    const svg = '<svg xmlns="http://www.w3.org/2000/svg" width="18" height="18"><rect width="18" height="18" rx="4" fill="#2a9f58"/><path d="M4 12V6h2l3 3 3-3h2v6h-2V9l-3 3-3-3v3z" fill="white"/></svg>';
    const icon = nativeImage.createFromDataURL(`data:image/svg+xml;base64,${Buffer.from(svg).toString('base64')}`);
    this.tray = new Tray(icon.resize({ width: 18, height: 18 }));
    this.tray.setToolTip('MC Cloud Save');
    this.tray.setContextMenu(Menu.buildFromTemplate([
      {
        label: 'Show MC Cloud Save',
        click: () => {
          this.desktopWindow?.show();
          this.desktopWindow?.focus();
        }
      },
      {
        label: 'Quit',
        click: () => {
          this.quitting = true;
          app.quit();
        }
      }
    ]));
    this.tray.on('click', () => this.desktopWindow?.show());
  }

  private installSecurityPolicy(): void {
    session.defaultSession.setPermissionRequestHandler((_webContents, _permission, callback) => callback(false));
    session.defaultSession.webRequest.onHeadersReceived((details, callback) => {
      callback({
        responseHeaders: {
          ...details.responseHeaders,
          'Content-Security-Policy': [
            "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; connect-src 'self' https://*.azurewebsites.net https://*.blob.core.windows.net; object-src 'none'; base-uri 'none'; frame-ancestors 'none'"
          ]
        }
      });
    });
  }
}

function isAllowedExternalUrl(value: string): boolean {
  try {
    const url = new URL(value);
    return url.protocol === 'https:' && EXTERNAL_URL_ALLOWLIST.has(url.hostname);
  } catch {
    return false;
  }
}
