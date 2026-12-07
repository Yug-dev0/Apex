export const APEX_ORIGIN = "apex://app" as const;

export const IPC_CHANNELS = {
  platform: "apex:platform",
  pickDirectory: "apex:pick-directory",
  pickFile: "apex:pick-file",
  settingsApply: "apex:settings-apply",
  settingsProbe: "apex:settings-probe",
  settingsProgress: "apex:settings-progress",
  lifecycleStatus: "apex:lifecycle-status",
  lifecycleChanged: "apex:lifecycle-changed",
  updatesState: "apex:updates-state",
  updatesCheck: "apex:updates-check",
  updatesDownload: "apex:updates-download",
  updatesInstall: "apex:updates-install",
  updatesChanged: "apex:updates-changed",
  preferencesGet: "apex:preferences-get",
  preferencesSet: "apex:preferences-set",
  deepLinkSubscribe: "apex:deep-link-subscribe",
  deepLinkUnsubscribe: "apex:deep-link-unsubscribe",
  deepLinkReceived: "apex:deep-link",
  navigateSubscribe: "apex:navigate-subscribe",
  navigateUnsubscribe: "apex:navigate-unsubscribe",
  navigateRequested: "apex:navigate",
  savePageAsPdf: "apex:save-page-as-pdf",
} as const;

export type ApplyPhase =
  | "validating"
  | "persisting"
  | "secrets"
  | "restarting"
  | "verifying"
  | "rolling-back"
  | "complete";

export interface ProgressEvent {
  phase: ApplyPhase;
  status: "started" | "ok" | "failed";
  message?: string;
}

export type LifecycleState = "starting" | "ready" | "restarting" | "recovery" | "stopping";

export interface LifecycleStatus {
  state: LifecycleState;
  recoveryMode: boolean;
}

/** "os": device keys are wrapped by the OS secure store; "file": the backend uses a 0600 key file. */
export type SecureStorageMode = "os" | "file";

export interface PlatformMetadata {
  desktop: true;
  platform: NodeJS.Platform;
  arch: string;
  version: string;
  secureStorage: SecureStorageMode;
  /** Preferred OS locale as a BCP 47 tag, e.g. "es-CO". */
  locale: string;
  recoveryMode: boolean;
}

export interface DesktopPreferences {
  keepRunningInBackground: boolean;
  launchAtLogin: boolean;
  autoDownloadUpdates: boolean;
}

export type DesktopPreferencesPatch = Partial<DesktopPreferences>;

export interface JoinDeepLink {
  kind: "join";
  code: string;
}

export type DeepLink = JoinDeepLink;

export type NavigationTarget = "activity" | "drive" | "settings" | "recovery-kit";

export interface NavigateRequest {
  target: NavigationTarget;
  attentionId?: string;
}

export interface SavePdfRequest {
  suggestedName?: string;
}

export interface SavePdfResult {
  saved: boolean;
  fileName?: string;
}

export interface PickerResult {
  canceled: boolean;
  path?: string;
}

export interface FilePickerRequest {
  title?: string;
  filters?: Array<{ name: string; extensions: string[] }>;
}

export interface DirectoryPickerRequest {
  title?: string;
}

export type SecretMutation =
  | { operation: "set"; value: string }
  | { operation: "clear" }
  | { operation: "unchanged" };

export interface SettingsApplyRequest {
  revision: number;
  values: Record<string, unknown>;
  secrets: Record<string, SecretMutation>;
  runProbes?: boolean;
  dataMigration?: "copy" | "use-empty";
}

export interface RestartPlan {
  mode: string;
  services: string[];
  affectedKeys: string[];
}

export interface SettingsApplyResult {
  ok: boolean;
  revision: number;
  restartPlan?: RestartPlan;
  rolledBack?: boolean;
  errors?: Array<{ key: string; code: string; message: string }>;
}

export type ProbeKind = "writable-directory" | "model-file" | "ffmpeg" | "ocr";

export interface ProbeRequest {
  kind: ProbeKind;
  path?: string;
}

export interface ProbeResult {
  status: "ok" | "failed";
  code?: string;
}

export type UpdateStatus =
  | "idle"
  | "checking"
  | "available"
  | "not-available"
  | "downloading"
  | "downloaded"
  | "installing"
  | "error";

export type UpdateInstallMode = "automatic" | "manual" | "unsupported";

export interface UpdateProgress {
  percent: number;
  transferredBytes: number;
  totalBytes: number;
  bytesPerSecond?: number;
}

export interface UpdateState {
  status: UpdateStatus;
  installMode: UpdateInstallMode;
  currentVersion: string;
  availableVersion?: string;
  releaseName?: string;
  releaseNotes?: string;
  releaseDate?: string;
  releaseUrl?: string;
  progress?: UpdateProgress;
  error?: { code: string; message?: string };
}

export interface UpdateInstallResult {
  action: "restarting" | "manual";
  packageManager?: string;
}

export interface ApexDesktopBridge {
  platform(): Promise<PlatformMetadata>;
  pickDirectory(request?: DirectoryPickerRequest): Promise<PickerResult>;
  pickFile(request?: FilePickerRequest): Promise<PickerResult>;
  settings: {
    apply(request: SettingsApplyRequest): Promise<SettingsApplyResult>;
    probe(request: ProbeRequest): Promise<ProbeResult>;
    onProgress(listener: (event: ProgressEvent) => void): () => void;
  };
  lifecycle: {
    status(): Promise<LifecycleStatus>;
    onStatus(listener: (status: LifecycleStatus) => void): () => void;
  };
  updates: {
    getState(): Promise<UpdateState>;
    check(): Promise<UpdateState>;
    download(): Promise<UpdateState>;
    install(): Promise<UpdateInstallResult>;
    onState(listener: (state: UpdateState) => void): () => void;
  };
  preferences: {
    get(): Promise<DesktopPreferences>;
    set(patch: DesktopPreferencesPatch): Promise<DesktopPreferences>;
  };
  onDeepLink(listener: (link: DeepLink) => void): () => void;
  onNavigate(listener: (request: NavigateRequest) => void): () => void;
  savePageAsPdf(request?: SavePdfRequest): Promise<SavePdfResult>;
}
