export interface MediaEnv {
  CLOUDINARY_CLOUD_NAME?: string;
  CLOUDINARY_API_KEY?: string;
  CLOUDINARY_API_SECRET?: string;
  IMAGEKIT_ID?: string;
  IMAGEKIT_PUBLIC_KEY?: string;
  IMAGEKIT_PRIVATE_KEY?: string;
}

function bytesToHex(bytes: ArrayBuffer): string {
  return Array.from(new Uint8Array(bytes))
    .map((b) => b.toString(16).padStart(2, '0'))
    .join('');
}

async function sha1Hex(input: string): Promise<string> {
  const data = new TextEncoder().encode(input);
  const digest = await globalThis.crypto.subtle.digest('SHA-1', data);
  return bytesToHex(digest);
}

async function hmacSha1Hex(keyStr: string, message: string): Promise<string> {
  const enc = new TextEncoder();
  const key = await globalThis.crypto.subtle.importKey(
    'raw',
    enc.encode(keyStr),
    { name: 'HMAC', hash: 'SHA-1' },
    false,
    ['sign'],
  );
  const sig = await globalThis.crypto.subtle.sign('HMAC', key, enc.encode(message));
  return bytesToHex(sig);
}

export async function signCloudinaryUpload(
  env: MediaEnv,
  params: { folder: string; publicId?: string; timestampSec?: number },
) {
  const { CLOUDINARY_CLOUD_NAME, CLOUDINARY_API_KEY, CLOUDINARY_API_SECRET } = env;
  if (!CLOUDINARY_CLOUD_NAME || !CLOUDINARY_API_KEY || !CLOUDINARY_API_SECRET) {
    throw new Error('Cloudinary credentials not configured on server');
  }
  const timestamp = params.timestampSec ?? Math.floor(Date.now() / 1000);
  const signPairs: Record<string, string | number> = {
    folder: params.folder,
    timestamp,
  };
  if (params.publicId) {
    signPairs.public_id = params.publicId;
  }
  const toSign = Object.keys(signPairs)
    .sort()
    .map((k) => `${k}=${signPairs[k]}`)
    .join('&');
  const signature = await sha1Hex(`${toSign}${CLOUDINARY_API_SECRET}`);

  return {
    provider: 'cloudinary' as const,
    cloudName: CLOUDINARY_CLOUD_NAME,
    apiKey: CLOUDINARY_API_KEY,
    folder: params.folder,
    publicId: params.publicId ?? null,
    timestamp,
    signature,
    uploadUrl: `https://api.cloudinary.com/v1_1/${CLOUDINARY_CLOUD_NAME}/image/upload`,
  };
}

export async function signImageKitUpload(
  env: MediaEnv,
  params: { token?: string; expireSec?: number } = {},
) {
  const { IMAGEKIT_ID, IMAGEKIT_PUBLIC_KEY, IMAGEKIT_PRIVATE_KEY } = env;
  if (!IMAGEKIT_ID || !IMAGEKIT_PUBLIC_KEY || !IMAGEKIT_PRIVATE_KEY) {
    throw new Error('ImageKit credentials not configured on server');
  }
  const token = params.token ?? globalThis.crypto.randomUUID();
  const expire = params.expireSec ?? Math.floor(Date.now() / 1000) + 600; // 10 min short-lived
  const signature = await hmacSha1Hex(IMAGEKIT_PRIVATE_KEY, `${token}${expire}`);

  return {
    provider: 'imagekit' as const,
    imagekitId: IMAGEKIT_ID,
    publicKey: IMAGEKIT_PUBLIC_KEY,
    token,
    expire,
    signature,
    uploadUrl: 'https://upload.imagekit.io/api/v1/files/upload',
  };
}
