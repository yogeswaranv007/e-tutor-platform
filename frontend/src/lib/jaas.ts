type ConferenceEvent = "videoConferenceJoined" | "readyToClose";
type Conference = {
  addListener: (event: ConferenceEvent, listener: () => void) => void;
  dispose: () => void;
  getIFrame: () => HTMLIFrameElement;
};
type Options = {
  roomName: string; jwt: string; parentNode: HTMLElement; width: string; height: string;
  configOverwrite: { toolbarButtons: string[]; disableInviteFunctions: boolean };
};
type ExternalApi = new (domain: string, options: Options) => Conference;

const domain = "8x8.vc";
let sdk: Promise<ExternalApi> | undefined;

function externalApi() {
  return (window as Window & { JitsiMeetExternalAPI?: ExternalApi }).JitsiMeetExternalAPI;
}

export function loadJaas(appId: string) {
  const existing = externalApi();
  if (existing) return Promise.resolve(existing);
  if (!/^vpaas-magic-cookie-[\w-]+$/.test(appId)) return Promise.reject(new Error("Invalid video application"));
  sdk ??= new Promise<ExternalApi>((resolve, reject) => {
    const script = document.createElement("script");
    const fail = () => {
      window.clearTimeout(timeout);
      script.remove();
      reject(new Error("Unable to load video"));
    };
    const timeout = window.setTimeout(fail, 12_000);
    script.src = `https://${domain}/${appId}/external_api.js`;
    script.referrerPolicy = "no-referrer";
    script.async = true;
    script.onload = () => {
      const api = externalApi();
      if (!api) return fail();
      window.clearTimeout(timeout);
      resolve(api);
    };
    script.onerror = fail;
    document.head.appendChild(script);
  }).catch(error => {
    sdk = undefined;
    throw error;
  });
  return sdk;
}

export async function mountConference(
  access: { appId: string; roomName: string; jwt: string },
  host: HTMLElement,
  signal: AbortSignal,
) {
  const Api = await loadJaas(access.appId);
  if (signal.aborted) return;
  const conference = new Api(domain, {
    roomName: access.roomName, jwt: access.jwt, parentNode: host, width: "100%", height: "100%",
    configOverwrite: {
      toolbarButtons: ["microphone", "camera", "desktop", "tileview", "settings", "hangup"],
      disableInviteFunctions: true,
    },
  });
  conference.getIFrame().title = "Live tutoring video";
  signal.addEventListener("abort", () => conference.dispose(), { once: true });
  return conference;
}
