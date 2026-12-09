const { app, BrowserWindow, dialog, ipcMain } = require('electron');
const path = require('path');
const fs = require('fs');
const http = require('http');
const net = require('net');
const { spawn } = require('child_process');

let backendPort = 18080;
let mainWindow = null;
let backendProcess = null;
let backendReady = false;

function findFreePort() {
  return new Promise((resolve, reject) => {
    const srv = net.createServer();
    srv.unref();
    srv.on('error', reject);
    srv.listen(0, '127.0.0.1', () => {
      const { port } = srv.address();
      srv.close(() => resolve(port));
    });
  });
}

function getHealthUrl() {
  return `http://127.0.0.1:${backendPort}/api/health`;
}

function resolveJavaBinary() {
  if (app.isPackaged) {
    const bundled = path.join(process.resourcesPath, 'jre21', 'bin', 'java.exe');
    if (fs.existsSync(bundled)) return bundled;
  }
  const adoptium = 'C:\\Program Files\\Eclipse Adoptium\\jdk-21.0.13.10002-hotspot\\bin\\java.exe';
  if (fs.existsSync(adoptium)) return adoptium;
  return 'java';
}

function resolveJarPath() {
  if (app.isPackaged) {
    return path.join(process.resourcesPath, 'backend', 'expense-manager-backend.jar');
  }
  return path.join(__dirname, '..', 'target', 'expense-manager-backend-2.0.0.jar');
}

function resolveDataDir() {
  if (app.isPackaged) {
    return path.join(app.getPath('userData'), 'data');
  }
  return path.join(__dirname, '..', 'data');
}

function pingHealth() {
  return new Promise((resolve) => {
    const req = http.get(getHealthUrl(), { timeout: 1500 }, (res) => {
      res.resume();
      resolve(res.statusCode === 200);
    });
    req.on('error', () => resolve(false));
    req.on('timeout', () => {
      req.destroy();
      resolve(false);
    });
  });
}

async function waitForBackend(maxAttempts = 45, intervalMs = 500) {
  for (let i = 0; i < maxAttempts; i++) {
    if (await pingHealth()) {
      backendReady = true;
      return true;
    }
    await new Promise((r) => setTimeout(r, intervalMs));
  }
  return false;
}

async function startBackend() {
  backendPort = await findFreePort();
  const javaBin = resolveJavaBinary();
  const jarPath = resolveJarPath();
  const dataDir = resolveDataDir();

  if (!fs.existsSync(jarPath)) {
    throw new Error(`Backend JAR not found at: ${jarPath}`);
  }

  fs.mkdirSync(dataDir, { recursive: true });

  return new Promise((resolve, reject) => {
    const args = [
      `-Dexpense.data.dir=${dataDir}`,
      '-jar',
      jarPath,
      `--server.port=${backendPort}`
    ];

    backendProcess = spawn(javaBin, args, {
      cwd: path.dirname(jarPath),
      stdio: ['ignore', 'pipe', 'pipe'],
      windowsHide: true
    });

    let stderrLog = '';
    backendProcess.stderr.on('data', (chunk) => {
      stderrLog += chunk.toString();
    });

    backendProcess.on('error', (err) => {
      reject(new Error(`Failed to launch Java backend: ${err.message}`));
    });

    backendProcess.on('exit', (code) => {
      if (!backendReady && code !== 0 && code !== null) {
        reject(new Error(`Backend exited early with code ${code}.\n${stderrLog.slice(-600)}`));
      }
    });

    waitForBackend().then((ok) => {
      if (ok) resolve();
      else reject(new Error(`Backend did not respond at ${getHealthUrl()} in time.\n${stderrLog.slice(-600)}`));
    });
  });
}

function stopBackend() {
  if (backendProcess && !backendProcess.killed) {
    try {
      if (process.platform === 'win32') {
        spawn('taskkill', ['/pid', String(backendProcess.pid), '/f', '/t'], { windowsHide: true });
      } else {
        backendProcess.kill('SIGTERM');
      }
    } catch (_) {
    }
    backendProcess = null;
  }
}

function createWindow() {
  mainWindow = new BrowserWindow({
    width: 1380,
    height: 880,
    minWidth: 1080,
    minHeight: 700,
    backgroundColor: '#0B1713',
    title: 'Personal Expense and Budget Manager',
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false
    }
  });

  mainWindow.setMenuBarVisibility(false);
  mainWindow.loadFile(path.join(__dirname, 'renderer', 'loading.html'));
}

ipcMain.handle('get-api-base', () => `http://127.0.0.1:${backendPort}/api`);

ipcMain.handle('select-directory', async () => {
  const res = await dialog.showOpenDialog(mainWindow, { properties: ['openDirectory'] });
  if (res.canceled || res.filePaths.length === 0) return null;
  return res.filePaths[0];
});

ipcMain.handle('save-binary-file', async (_event, { defaultName, base64Data }) => {
  const res = await dialog.showSaveDialog(mainWindow, { defaultPath: defaultName });
  if (res.canceled || !res.filePath) return null;
  fs.writeFileSync(res.filePath, Buffer.from(base64Data, 'base64'));
  return res.filePath;
});

app.whenReady().then(async () => {
  createWindow();
  try {
    await startBackend();
    if (mainWindow && !mainWindow.isDestroyed()) {
      await mainWindow.loadFile(path.join(__dirname, 'renderer', 'index.html'));
    }
  } catch (err) {
    if (mainWindow && !mainWindow.isDestroyed()) {
      dialog.showErrorBox('Backend Startup Error', err.message);
    }
    stopBackend();
    app.quit();
  }
});

app.on('before-quit', () => stopBackend());
app.on('window-all-closed', () => {
  stopBackend();
  app.quit();
});
