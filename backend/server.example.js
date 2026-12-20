/**
 * Reference Node.js / Express Companion Backend for Cardora
 * - Hosts public digital business cards at GET /card/:slug and GET /card/:slug/contact.vcf
 * - Issues & updates Google Wallet Generic Pass objects using server-side RS256 JWT signing
 *
 * Security: Deploy behind HTTPS. Keep service account credentials strictly in server env vars.
 */
// Required packages on your backend host: express, google-auth-library, jsonwebtoken
import express from 'express';
import jwt from 'jsonwebtoken';
import { GoogleAuth } from 'google-auth-library';
import crypto from 'crypto';

const app = express();
app.use(express.json({ limit: '4mb' }));

const ISSUER_ID = (process.env.GOOGLE_WALLET_ISSUER_ID || process.env.WALLET_ISSUER_ID || '').trim();
const CLASS_SUFFIX = (process.env.GOOGLE_WALLET_CLASS_SUFFIX || process.env.WALLET_CLASS_SUFFIX || 'cardora_business_card_v1').trim();
const CLASS_ID = `${ISSUER_ID}.${CLASS_SUFFIX}`;
const WALLET_LOGO_URL = (process.env.GOOGLE_WALLET_LOGO_URL || process.env.WALLET_LOGO_URL || '').trim();
const PUBLIC_BASE_URL = (process.env.PUBLIC_BASE_URL || 'https://cardora.example').replace(/\/$/, '');

// Replace in-memory Map with PostgreSQL / Firestore / Cloud SQL in production
const hostedCards = new Map();

function escapeHtml(str = '') {
  return String(str).replace(/[&<>"']/g, (m) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[m]));
}

// 1. Publish Hosted Card
app.post('/api/v1/hosted-cards', (req, res) => {
  const proof = req.header('X-Cardora-Ownership-Proof');
  if (!proof) return res.status(401).json({ error: 'Missing ownership proof' });

  const slug = crypto.randomBytes(6).toString('base64url');
  const publishedAt = Date.now();
  hostedCards.set(slug, { ownerProof: proof, payload: req.body, publishedAt });

  res.status(201).json({
    publicSlug: slug,
    publicUrl: `${PUBLIC_BASE_URL}/card/${slug}`,
    publishedAt,
  });
});

// 2. Update Hosted Card
app.put('/api/v1/hosted-cards/:slug', (req, res) => {
  const proof = req.header('X-Cardora-Ownership-Proof');
  const record = hostedCards.get(req.params.slug);
  if (!record) return res.status(404).json({ error: 'Not found' });
  if (record.ownerProof !== proof) return res.status(403).json({ error: 'Ownership mismatch' });

  const publishedAt = Date.now();
  hostedCards.set(req.params.slug, { ownerProof: proof, payload: req.body, publishedAt });
  res.json({
    publicSlug: req.params.slug,
    publicUrl: `${PUBLIC_BASE_URL}/card/${req.params.slug}`,
    publishedAt,
  });
});

// 3. Unpublish Hosted Card
app.delete('/api/v1/hosted-cards/:slug', (req, res) => {
  const proof = req.header('X-Cardora-Ownership-Proof');
  const record = hostedCards.get(req.params.slug);
  if (!record) return res.status(404).json({ error: 'Not found' });
  if (record.ownerProof !== proof) return res.status(403).json({ error: 'Ownership mismatch' });
  hostedCards.delete(req.params.slug);
  res.status(204).end();
});

// 4. Public Hosted Business Card Webpage (Android, iOS, Desktop browsers)
function sanitizeBase64Image(b64) {
  if (typeof b64 !== 'string' || b64.length === 0 || b64.length > 3_500_000) return '';
  return /^[A-Za-z0-9+/=]+$/.test(b64) ? b64 : '';
}

app.get('/card/:slug', (req, res) => {
  const record = hostedCards.get(req.params.slug);
  if (!record) return res.status(404).send('Business card not found.');
  const p = record.payload;
  const accent = /^#[0-9A-Fa-f]{6}$/.test(p.accentColorHex || '') ? p.accentColorHex : '#60A5FA';
  const coverB64 = sanitizeBase64Image(p.coverBase64);
  const photoB64 = sanitizeBase64Image(p.photoBase64);

  res.type('html').send(`<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>${escapeHtml(p.fullName)} — Cardora</title>
<style>
  body{margin:0;background:#0B1220;color:#F1F5F9;font-family:system-ui,-apple-system,sans-serif;display:flex;justify-content:center;padding:24px}
  .card{max-width:440px;width:100%;background:#111C2E;border:1px solid #2B3D57;border-radius:22px;overflow:hidden}
  .cover{width:100%;height:132px;object-fit:cover;display:block}
  .body{padding:24px}
  .avatar{width:68px;height:68px;border-radius:50%;object-fit:cover;border:2px solid ${accent};margin-bottom:12px}
  .accent{color:${accent}} .btn{display:block;text-align:center;background:${accent};color:#0B1220;text-decoration:none;font-weight:700;padding:14px;border-radius:12px;margin-top:18px}
  .item{padding:10px 0;border-bottom:1px solid #1F2E44} a{color:#F1F5F9;text-decoration:none}
</style></head>
<body><main class="card">
  ${coverB64 ? `<img class="cover" src="data:image/jpeg;base64,${coverB64}" alt="Cover image">` : ''}
  <div class="body">
    ${photoB64 ? `<img class="avatar" src="data:image/jpeg;base64,${photoB64}" alt="${escapeHtml(p.fullName)}">` : ''}
    <h1>${escapeHtml(p.fullName)}</h1>
    ${p.title ? `<p class="accent">${escapeHtml(p.title)}</p>` : ''}
    ${p.organization ? `<p>${escapeHtml(p.organization)}</p>` : ''}
    ${p.bio ? `<p>${escapeHtml(p.bio)}</p>` : ''}
    ${(p.phones || []).map((ph) => `<div class="item"><a href="tel:${escapeHtml(ph.number)}">${escapeHtml(ph.label)}: ${escapeHtml(ph.number)}</a></div>`).join('')}
    ${(p.emails || []).map((em) => `<div class="item"><a href="mailto:${escapeHtml(em.address)}">${escapeHtml(em.label)}: ${escapeHtml(em.address)}</a></div>`).join('')}
    ${(p.websites || []).map((w) => `<div class="item"><a href="${escapeHtml(w.url)}" rel="noopener">${escapeHtml(w.label)}</a></div>`).join('')}
    <a class="btn" href="/card/${encodeURIComponent(req.params.slug)}/contact.vcf">Save Contact (.vcf)</a>
  </div>
</main></body></html>`);
});

// 5. Public Hosted Card VCF Download
app.get('/card/:slug/contact.vcf', (req, res) => {
  const record = hostedCards.get(req.params.slug);
  if (!record) return res.status(404).end();
  const p = record.payload;
  const lines = [
    'BEGIN:VCARD',
    'VERSION:3.0',
    `FN;CHARSET=UTF-8:${p.fullName}`,
    ...(p.organization ? [`ORG;CHARSET=UTF-8:${p.organization}`] : []),
    ...(p.title ? [`TITLE;CHARSET=UTF-8:${p.title}`] : []),
    ...(p.phones || []).map((ph) => `TEL;TYPE=VOICE:${ph.number}`),
    ...(p.emails || []).map((em) => `EMAIL;TYPE=INTERNET:${em.address}`),
    ...(p.websites || []).map((w) => `URL:${w.url}`),
    'END:VCARD',
  ];
  res.setHeader('Content-Type', 'text/x-vcard; charset=utf-8');
  res.setHeader('Content-Disposition', `attachment; filename="${encodeURIComponent(p.fullName || 'contact')}.vcf"`);
  res.send(lines.join('\r\n') + '\r\n');
});

// 6. Google Wallet Generic Class & Object helpers
const walletOwners = new Map();

function sanitizeHexColor(hex) {
  return /^#[0-9A-Fa-f]{6}$/.test(hex || '') ? hex : '#122342';
}

function isValidIssuerId(id) {
  return /^\d{5,30}$/.test(id || '');
}

function isValidPassObjectSuffix(suffix) {
  return /^[A-Za-z0-9._-]{1,64}$/.test(suffix || '');
}

function sanitizeHttpsUrl(url) {
  return typeof url === 'string' && /^https:\/\/\S+$/i.test(url.trim()) ? url.trim() : '';
}

function buildTextModules(body) {
  const modules = [];
  if (body.email) modules.push({ id: 'email', header: 'Email', body: String(body.email) });
  if (body.phone) modules.push({ id: 'phone', header: 'Phone', body: String(body.phone) });
  if (body.department) modules.push({ id: 'department', header: 'Department', body: String(body.department) });
  if (body.website) modules.push({ id: 'website', header: 'Website', body: String(body.website) });
  return modules;
}

function buildGenericObject(objectId, body) {
  const textModules = buildTextModules(body);
  const logoUri = sanitizeHttpsUrl(body.heroImageUrl) || sanitizeHttpsUrl(WALLET_LOGO_URL);
  const hostedUrl = sanitizeHttpsUrl(body.hostedCardUrl);
  const websiteUrl = sanitizeHttpsUrl(body.website);
  const uris = [];
  if (hostedUrl) {
    uris.push({ id: 'hosted_card', uri: hostedUrl, description: 'View Digital Business Card' });
  }
  if (websiteUrl && websiteUrl !== hostedUrl) {
    uris.push({ id: 'website_link', uri: websiteUrl, description: 'Website' });
  }

  return {
    id: objectId,
    classId: CLASS_ID,
    state: 'ACTIVE',
    genericType: 'GENERIC_TYPE_UNSPECIFIED',
    hexBackgroundColor: sanitizeHexColor(body.accentHex),
    cardTitle: { defaultValue: { language: 'en-US', value: body.organization || 'Cardora' } },
    subheader: body.title ? { defaultValue: { language: 'en-US', value: body.title } } : undefined,
    header: { defaultValue: { language: 'en-US', value: body.displayName } },
    logo: logoUri
      ? {
          sourceUri: { uri: logoUri },
          contentDescription: { defaultValue: { language: 'en-US', value: 'Cardora business card logo' } },
        }
      : undefined,
    textModulesData: textModules.length > 0 ? textModules : undefined,
    barcode: {
      type: 'QR_CODE',
      value: body.qrPayload,
      alternateText: hostedUrl ? 'Scan to view card' : 'Scan to save contact',
    },
    linksModuleData: uris.length > 0 ? { uris } : undefined,
  };
}

async function ensureGenericClass(client) {
  const classUrl = `https://walletobjects.googleapis.com/walletobjects/v1/genericClass/${encodeURIComponent(CLASS_ID)}`;
  try {
    await client.request({ url: classUrl, method: 'GET' });
  } catch (err) {
    if (err?.response?.status !== 404) throw err;
    await client.request({
      url: 'https://walletobjects.googleapis.com/walletobjects/v1/genericClass',
      method: 'POST',
      data: {
        id: CLASS_ID,
        classTemplateInfo: {
          cardTemplateOverride: {
            cardRowTemplateInfos: [
              { twoItems: { startItem: { firstValue: { fields: [{ fieldPath: "object.textModulesData['email']" }] } }, endItem: { firstValue: { fields: [{ fieldPath: "object.textModulesData['phone']" }] } } } },
              { twoItems: { startItem: { firstValue: { fields: [{ fieldPath: "object.textModulesData['department']" }] } }, endItem: { firstValue: { fields: [{ fieldPath: "object.textModulesData['website']" }] } } } },
            ],
          },
        },
      },
    });
  }
}

// 7. Google Wallet Generic Pass Creation & RS256 JWT Signing
app.post('/api/v1/wallet/passes', async (req, res) => {
  const proof = req.header('X-Cardora-Ownership-Proof');
  if (!proof) return res.status(401).json({ error: 'Missing ownership proof' });

  if (!isValidIssuerId(ISSUER_ID) || !process.env.GOOGLE_SERVICE_ACCOUNT_EMAIL || !process.env.GOOGLE_SERVICE_ACCOUNT_PRIVATE_KEY) {
    return res.status(503).json({ error: 'Google Wallet issuer credentials not configured on server.' });
  }

  const body = req.body;
  if (!body?.passObjectId || !body?.displayName || !body?.qrPayload) {
    return res.status(400).json({ error: 'passObjectId, displayName, and qrPayload are required.' });
  }
  if (!isValidPassObjectSuffix(body.passObjectId)) {
    return res.status(400).json({ error: 'Invalid passObjectId format.' });
  }

  const existingOwner = walletOwners.get(body.passObjectId);
  if (existingOwner && existingOwner !== proof) {
    return res.status(403).json({ error: 'Ownership mismatch for passObjectId.' });
  }
  walletOwners.set(body.passObjectId, proof);

  const auth = new GoogleAuth({ scopes: ['https://www.googleapis.com/auth/wallet_object.issuer'] });
  const client = await auth.getClient();
  await ensureGenericClass(client);

  const objectId = `${ISSUER_ID}.${body.passObjectId}`;
  const genericObject = buildGenericObject(objectId, body);

  const origins = process.env.WALLET_WEB_ORIGINS
    ? process.env.WALLET_WEB_ORIGINS.split(',').map((s) => s.trim()).filter(Boolean)
    : [];

  const claims = {
    iss: process.env.GOOGLE_SERVICE_ACCOUNT_EMAIL,
    aud: 'google',
    typ: 'savetowallet',
    origins,
    payload: { genericObjects: [genericObject] },
  };
  const privateKey = process.env.GOOGLE_SERVICE_ACCOUNT_PRIVATE_KEY.replace(/\\n/g, '\n');
  const saveJwt = jwt.sign(claims, privateKey, { algorithm: 'RS256' });

  res.json({
    passObjectId: body.passObjectId,
    saveJwt,
    saveUrl: `https://pay.google.com/gp/v/save/${saveJwt}`,
    updatedAt: Date.now(),
  });
});

// 8. Google Wallet Pass In-Place Update (Prevents Duplicate Passes)
app.put('/api/v1/wallet/passes/:objectId', async (req, res) => {
  const proof = req.header('X-Cardora-Ownership-Proof');
  if (!proof) return res.status(401).json({ error: 'Missing ownership proof' });

  if (!isValidPassObjectSuffix(req.params.objectId)) {
    return res.status(400).json({ error: 'Invalid passObjectId format.' });
  }

  const existingOwner = walletOwners.get(req.params.objectId);
  if (existingOwner && existingOwner !== proof) {
    return res.status(403).json({ error: 'Ownership mismatch' });
  }

  if (!isValidIssuerId(ISSUER_ID)) {
    return res.status(503).json({ error: 'Google Wallet issuer credentials not configured on server.' });
  }

  const auth = new GoogleAuth({ scopes: ['https://www.googleapis.com/auth/wallet_object.issuer'] });
  const client = await auth.getClient();
  const fullObjectId = `${ISSUER_ID}.${req.params.objectId}`;
  const url = `https://walletobjects.googleapis.com/walletobjects/v1/genericObject/${encodeURIComponent(fullObjectId)}`;
  try {
    await client.request({
      url,
      method: 'PATCH',
      data: buildGenericObject(fullObjectId, req.body),
    });
    res.json({ passObjectId: req.params.objectId, saveJwt: '', saveUrl: null, updatedAt: Date.now() });
  } catch (err) {
    if (err?.response?.status === 404) {
      return res.status(404).json({ error: 'Pass object not yet issued' });
    }
    return res.status(502).json({ error: 'Failed to update Google Wallet object' });
  }
});

app.listen(process.env.PORT || 8080);
