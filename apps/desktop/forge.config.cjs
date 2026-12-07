const path = require("node:path");
const { FusesPlugin } = require("@electron-forge/plugin-fuses");
const { FuseV1Options, FuseVersion } = require("@electron/fuses");

const sidecarBundle = path.join(__dirname, "resources", "sidecars", `${process.platform}-${process.arch}`);
const iconRoot = path.join(__dirname, "resources", "icons", "apex");
// Written by scripts/write-build-config.mjs (npm run build:config) before packaging.
const buildConfig = path.join(__dirname, "resources", "build-config.json");
const trayIcons = path.join(__dirname, "resources", "tray");
// llama-server (smart search, D4) next to apex-sidecar: scripts/build-sidecar.mjs copies the output of
// scripts/build-llama-server.{sh,ps1} there. APEX_SKIP_LLAMA_SERVER=1 is for development packages only.
const llamaServer = process.env.APEX_SKIP_LLAMA_SERVER === "1" ? [] : [path.join(sidecarBundle, "llama-server")];

// Linux registers only the apex:// scheme. Declaring image/document MIME types could make Apex the
// default opener on some desktops; files still reach Apex via "Open with" (`%U`) and drag and drop.
const linuxMimeTypes = ["x-scheme-handler/apex"];
const isMacSigning = process.env.APEX_MAC_SIGNING === "1";
const isWindowsSigning = process.env.APEX_WINDOWS_SIGNING === "1";

function required(name) {
  const value = process.env[name];
  if (!value) throw new Error(`${name} is required when release signing is enabled`);
  return value;
}

const macSigning = isMacSigning ? {
  osxSign: { identity: required("APPLE_SIGNING_IDENTITY") },
  osxNotarize: {
    appleId: required("APPLE_ID"),
    appleIdPassword: required("APPLE_APP_SPECIFIC_PASSWORD"),
    teamId: required("APPLE_TEAM_ID"),
  },
} : {};
const windowsSigning = isWindowsSigning ? {
  windowsSign: {
    certificateFile: required("WINDOWS_CERTIFICATE_FILE"),
    certificatePassword: required("WINDOWS_CERTIFICATE_PASSWORD"),
  },
} : {};

module.exports = {
  outDir: path.resolve(__dirname, "../../dist/desktop"),
  packagerConfig: {
    asar: true,
    executableName: "apex",
    appBundleId: "app.apex.desktop",
    appCategoryType: "public.app-category.productivity",
    protocols: [{ name: "Apex", schemes: ["apex"] }],
    extendInfo: {
      // "Open with Apex" for any file without becoming the default handler.
      CFBundleDocumentTypes: [{
        CFBundleTypeName: "Apex",
        CFBundleTypeRole: "Viewer",
        LSHandlerRank: "Alternate",
        LSItemContentTypes: ["public.data"],
      }],
    },
    icon: process.platform === "darwin" ? `${iconRoot}.icns` : process.platform === "win32" ? `${iconRoot}.ico` : `${iconRoot}.png`,
    ...macSigning,
    ...windowsSigning,
    extraResource: [path.join(sidecarBundle, "apex-sidecar"), buildConfig, trayIcons].concat(llamaServer),
    ignore: [
      /^\/src($|\/)/,
      /^\/tests($|\/)/,
      /^\/scripts($|\/)/,
      /^\/resources($|\/)/,
      /^\/node_modules\/\.cache($|\/)/,
    ],
  },
  makers: [
    {
      name: "@electron-forge/maker-squirrel",
      platforms: ["win32"],
      config: {
        name: "apex",
        setupIcon: `${iconRoot}.ico`,
        ...(isWindowsSigning ? {
          certificateFile: required("WINDOWS_CERTIFICATE_FILE"),
          certificatePassword: required("WINDOWS_CERTIFICATE_PASSWORD"),
        } : {}),
      },
    },
    { name: "@electron-forge/maker-dmg", platforms: ["darwin"], config: { format: "ULFO", icon: `${iconRoot}.icns` } },
    { name: "@electron-forge/maker-zip", platforms: ["darwin", "linux"] },
    {
      name: "@electron-forge/maker-deb",
      platforms: ["linux"],
      config: {
        options: {
          maintainer: "Apex",
          homepage: "https://github.com/Yug-dev0/Apex",
          categories: ["Utility"],
          bin: "apex",
          icon: `${iconRoot}.png`,
          mimeType: linuxMimeTypes,
        },
      },
    },
  ],
  plugins: [
    new FusesPlugin({
      version: FuseVersion.V1,
      [FuseV1Options.RunAsNode]: false,
      [FuseV1Options.EnableCookieEncryption]: true,
      [FuseV1Options.EnableNodeOptionsEnvironmentVariable]: false,
      [FuseV1Options.EnableNodeCliInspectArguments]: false,
      [FuseV1Options.EnableEmbeddedAsarIntegrityValidation]: true,
      [FuseV1Options.OnlyLoadAppFromAsar]: true,
    }),
  ],
};
