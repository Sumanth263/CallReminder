const path = require('path');
require('dotenv').config({ path: path.join(__dirname, '.env') });

const crypto = require('crypto');
const express = require('express');
const cors = require('cors');
const multer = require('multer');
const fs = require('fs');

const app = express();
const PORT = Number(process.env.PORT || 3000);

const DATA_DIR = path.join(__dirname, 'data');
const STORE_PATH = path.join(DATA_DIR, 'store.json');
const UPLOADS_DIR = path.join(__dirname, 'uploads');

fs.mkdirSync(DATA_DIR, { recursive: true });
fs.mkdirSync(UPLOADS_DIR, { recursive: true });

app.set('trust proxy', true);
app.use(cors());
app.use(express.json({ limit: '2mb' }));
app.use(express.urlencoded({ extended: true }));

const DEFAULT_STORE = {
  isActivated: false,
  schedule: {
    activityName: 'Writing an exam',
    startDateTime: '',
    endDateTime: '',
    messageText: 'Hello, I am currently writing an exam. Please call me back later. Thank you.',
    simCarrier: 'Airtel',
    vobizNumber: process.env.VOBIZ_PHONE_NUMBER || '',
    audioFilename: null,
    updatedAt: null
  },
  calls: []
};

function readStore() {
  try {
    if (!fs.existsSync(STORE_PATH)) {
      fs.writeFileSync(STORE_PATH, JSON.stringify(DEFAULT_STORE, null, 2), 'utf8');
      return JSON.parse(JSON.stringify(DEFAULT_STORE));
    }
    const raw = fs.readFileSync(STORE_PATH, 'utf8');
    const parsed = JSON.parse(raw);
    return {
      isActivated: Boolean(parsed.isActivated),
      schedule: { ...DEFAULT_STORE.schedule, ...(parsed.schedule || {}) },
      calls: Array.isArray(parsed.calls) ? parsed.calls : []
    };
  } catch (err) {
    console.error('Failed to read store.json, using defaults:', err.message);
    return JSON.parse(JSON.stringify(DEFAULT_STORE));
  }
}

function writeStore(store) {
  fs.writeFileSync(STORE_PATH, JSON.stringify(store, null, 2), 'utf8');
}

async function syncScheduleToSupabase(store) {
  const supabaseUrl = (process.env.SUPABASE_URL || '').trim().replace(/\/+$/, '');
  const supabaseKey = (process.env.SUPABASE_ANON_KEY || '').trim();
  if (!supabaseUrl || !supabaseKey) return;

  try {
    const res = await fetch(`${supabaseUrl}/rest/v1/schedules`, {
      method: 'POST',
      headers: {
        apikey: supabaseKey,
        Authorization: `Bearer ${supabaseKey}`,
        'Content-Type': 'application/json',
        Prefer: 'return=minimal'
      },
      body: JSON.stringify({
        activity_name: store.schedule.activityName,
        start_date_time: store.schedule.startDateTime || null,
        end_date_time: store.schedule.endDateTime || null,
        message_text: store.schedule.messageText || '',
        sim_carrier: store.schedule.simCarrier || 'Airtel',
        vobiz_number: store.schedule.vobizNumber || process.env.VOBIZ_PHONE_NUMBER || null,
        audio_filename: store.schedule.audioFilename || null,
        is_activated: Boolean(store.isActivated),
        updated_at: new Date().toISOString()
      })
    });
    if (!res.ok) {
      console.warn('[SUPABASE] Schedule sync failed:', res.status, await res.text());
    }
  } catch (err) {
    console.warn('[SUPABASE] Schedule sync skipped:', err.message);
  }
}

async function syncCallToSupabase(callRecord) {
  const supabaseUrl = (process.env.SUPABASE_URL || '').trim().replace(/\/+$/, '');
  const supabaseKey = (process.env.SUPABASE_ANON_KEY || '').trim();
  if (!supabaseUrl || !supabaseKey) return;

  try {
    const res = await fetch(`${supabaseUrl}/rest/v1/call_logs?on_conflict=call_uuid`, {
      method: 'POST',
      headers: {
        apikey: supabaseKey,
        Authorization: `Bearer ${supabaseKey}`,
        'Content-Type': 'application/json',
        Prefer: 'resolution=merge-duplicates,return=minimal'
      },
      body: JSON.stringify({
        call_uuid: callRecord.callUuid,
        caller_number: callRecord.callerNumber || 'Unknown',
        to_number: callRecord.toNumber || null,
        activity_name: callRecord.activityName || null,
        duration_seconds: Number(callRecord.duration || 0),
        status: callRecord.status || 'unknown',
        hangup_cause: callRecord.hangupCause || null,
        is_mock: Boolean(callRecord.mock),
        called_at: callRecord.timestamp || new Date().toISOString()
      })
    });
    if (!res.ok) {
      console.warn('[SUPABASE] Call log sync failed:', res.status, await res.text());
    }
  } catch (err) {
    console.warn('[SUPABASE] Call log sync skipped:', err.message);
  }
}

function escapeXml(unsafe) {
  return String(unsafe || '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&apos;');
}

function getPublicBaseUrl(req) {
  const configured = (process.env.PUBLIC_BASE_URL || '').trim().replace(/\/+$/, '');
  if (configured) return configured;
  const proto = req.get('x-forwarded-proto') || req.protocol || 'http';
  const host = req.get('x-forwarded-host') || req.get('host') || `localhost:${PORT}`;
  return `${proto}://${host}`;
}

function parseScheduleDate(dateStr) {
  if (!dateStr) return null;
  const hasZone = /([zZ]|[+-]\d{2}:\d{2})$/.test(dateStr.trim());
  const normalized = hasZone
    ? dateStr.trim()
    : `${dateStr.trim()}${process.env.DEFAULT_TIMEZONE_OFFSET || '+05:30'}`;
  const d = new Date(normalized);
  return Number.isNaN(d.getTime()) ? null : d;
}

function isScheduleActiveNow(store, now = new Date()) {
  if (!store.isActivated) return false;
  const { startDateTime, endDateTime } = store.schedule || {};
  if (!startDateTime || !endDateTime) {
    return true;
  }
  const start = parseScheduleDate(startDateTime);
  const end = parseScheduleDate(endDateTime);
  if (!start || !end) {
    return true;
  }
  return now >= start && now <= end;
}

function verifyVobizSignature(req) {
  if (String(process.env.VERIFY_VOBIZ_SIGNATURE || '').toLowerCase() !== 'true') {
    return true;
  }
  const token = process.env.VOBIZ_AUTH_TOKEN;
  if (!token) {
    console.warn('VERIFY_VOBIZ_SIGNATURE=true but VOBIZ_AUTH_TOKEN is empty; skipping check');
    return true;
  }

  const sigHeader = req.get('X-Vobiz-Signature-V2') || req.get('X-Vobiz-Signature');
  if (!sigHeader) {
    return false;
  }

  const fullUrl = `${getPublicBaseUrl(req)}${req.originalUrl}`;
  const hmac256 = crypto.createHmac('sha256', token).update(fullUrl).digest('base64');
  const hmac1 = crypto.createHmac('sha1', token).update(fullUrl).digest('base64');

  const candidates = [hmac256, hmac1];
  return candidates.some((expected) => {
    const a = Buffer.from(sigHeader);
    const b = Buffer.from(expected);
    return a.length === b.length && crypto.timingSafeEqual(a, b);
  });
}

// Multer storage for local audio uploads
const storage = multer.diskStorage({
  destination: (_req, _file, cb) => cb(null, UPLOADS_DIR),
  filename: (_req, file, cb) => {
    const ext = path.extname(file.originalname || '').toLowerCase() || '.wav';
    const safeExt = ['.wav', '.mp3', '.m4a', '.aac', '.ogg'].includes(ext) ? ext : '.wav';
    cb(null, `voice_${Date.now()}${safeExt}`);
  }
});

const upload = multer({
  storage,
  limits: { fileSize: 15 * 1024 * 1024 }
});

// 1. Health check
app.get('/health', (req, res) => {
  const store = readStore();
  const audioExists = Boolean(
    store.schedule.audioFilename &&
      fs.existsSync(path.join(UPLOADS_DIR, path.basename(store.schedule.audioFilename)))
  );

  res.json({
    status: 'ok',
    port: PORT,
    publicBaseUrl: getPublicBaseUrl(req),
    isActivated: store.isActivated,
    scheduleActiveNow: isScheduleActiveNow(store),
    hasAudio: audioExists,
    audioFilename: store.schedule.audioFilename || null,
    vobizConfigured: Boolean(process.env.VOBIZ_AUTH_ID && process.env.VOBIZ_AUTH_TOKEN),
    timestamp: new Date().toISOString()
  });
});

// 2. Save schedule & configuration
app.post('/schedule', (req, res) => {
  const store = readStore();
  const body = req.body || {};

  store.schedule = {
    ...store.schedule,
    activityName: body.activityName ?? store.schedule.activityName,
    startDateTime: body.startDateTime ?? store.schedule.startDateTime,
    endDateTime: body.endDateTime ?? store.schedule.endDateTime,
    messageText: body.messageText ?? store.schedule.messageText,
    simCarrier: body.simCarrier ?? store.schedule.simCarrier,
    vobizNumber: body.vobizNumber ?? store.schedule.vobizNumber,
    audioFilename: body.audioFilename !== undefined ? body.audioFilename : store.schedule.audioFilename,
    updatedAt: new Date().toISOString()
  };

  if (typeof body.isActivated === 'boolean') {
    store.isActivated = body.isActivated;
  }

  writeStore(store);
  syncScheduleToSupabase(store);
  res.json({
    ok: true,
    isActivated: store.isActivated,
    scheduleActiveNow: isScheduleActiveNow(store),
    schedule: store.schedule
  });
});

// 3. Get current schedule
app.get('/schedule', (req, res) => {
  const store = readStore();
  const baseUrl = getPublicBaseUrl(req);
  const audioUrl = store.schedule.audioFilename
    ? `${baseUrl}/audio/${encodeURIComponent(store.schedule.audioFilename)}`
    : null;

  res.json({
    isActivated: store.isActivated,
    scheduleActiveNow: isScheduleActiveNow(store),
    publicBaseUrl: baseUrl,
    audioUrl,
    schedule: store.schedule
  });
});

// 4. Upload generated or prerecorded audio file
app.post('/audio/upload', upload.single('audio'), (req, res) => {
  if (!req.file) {
    return res.status(400).json({ ok: false, error: 'Missing audio file field named "audio"' });
  }

  const store = readStore();
  store.schedule.audioFilename = req.file.filename;
  store.schedule.updatedAt = new Date().toISOString();
  writeStore(store);

  const audioUrl = `${getPublicBaseUrl(req)}/audio/${encodeURIComponent(req.file.filename)}`;
  console.log(`[AUDIO] Uploaded ${req.file.filename} (${req.file.size} bytes) -> ${audioUrl}`);

  return res.json({
    ok: true,
    filename: req.file.filename,
    size: req.file.size,
    url: audioUrl
  });
});

// 5. Serve uploaded audio files
app.get('/audio/:filename', (req, res) => {
  const safeName = path.basename(req.params.filename);
  const filePath = path.join(UPLOADS_DIR, safeName);

  if (!fs.existsSync(filePath)) {
    return res.status(404).json({ error: 'Audio file not found' });
  }

  const ext = path.extname(safeName).toLowerCase();
  const mimeMap = {
    '.wav': 'audio/wav',
    '.mp3': 'audio/mpeg',
    '.m4a': 'audio/mp4',
    '.aac': 'audio/aac',
    '.ogg': 'audio/ogg'
  };

  res.setHeader('Content-Type', mimeMap[ext] || 'application/octet-stream');
  res.setHeader('Accept-Ranges', 'bytes');
  return res.sendFile(filePath);
});

// 6. Activate automated voice message
app.post('/activate', (req, res) => {
  const store = readStore();
  const body = req.body || {};

  if (Object.keys(body).length > 0) {
    store.schedule = {
      ...store.schedule,
      activityName: body.activityName ?? store.schedule.activityName,
      startDateTime: body.startDateTime ?? store.schedule.startDateTime,
      endDateTime: body.endDateTime ?? store.schedule.endDateTime,
      messageText: body.messageText ?? store.schedule.messageText,
      simCarrier: body.simCarrier ?? store.schedule.simCarrier,
      vobizNumber: body.vobizNumber ?? store.schedule.vobizNumber,
      updatedAt: new Date().toISOString()
    };
  }

  store.isActivated = true;
  writeStore(store);
  syncScheduleToSupabase(store);

  console.log(`[STATE] Activated schedule: "${store.schedule.activityName}"`);
  res.json({
    ok: true,
    isActivated: true,
    scheduleActiveNow: isScheduleActiveNow(store),
    schedule: store.schedule
  });
});

// 7. Deactivate automated voice message
app.post('/deactivate', (_req, res) => {
  const store = readStore();
  store.isActivated = false;
  writeStore(store);
  syncScheduleToSupabase(store);

  console.log('[STATE] Deactivated automated voice message');
  res.json({
    ok: true,
    isActivated: false,
    scheduleActiveNow: false,
    reminder: 'Remember to disable call forwarding manually on your Airtel/Jio SIM.'
  });
});

// 8. Vobiz incoming call webhook (answer_url) -> returns VobizXML
function handleVobizIncoming(req, res) {
  if (!verifyVobizSignature(req)) {
    console.warn('[VOBIZ] Invalid webhook signature rejected');
    return res.status(403).send('Invalid signature');
  }

  const params = { ...(req.query || {}), ...(req.body || {}) };
  const callUuid = params.CallUUID || params.call_uuid || `local-${Date.now()}`;
  const callerNumber = params.From || params.from || 'Unknown';
  const toNumber = params.To || params.to || process.env.VOBIZ_PHONE_NUMBER || '';
  const isMock = String(req.get('x-mock-vobiz') || '').toLowerCase() === 'true';

  const store = readStore();
  const activeNow = isScheduleActiveNow(store);
  const baseUrl = getPublicBaseUrl(req);
  const audioFilename = store.schedule.audioFilename
    ? path.basename(store.schedule.audioFilename)
    : null;
  const hasAudioFile = Boolean(audioFilename && fs.existsSync(path.join(UPLOADS_DIR, audioFilename)));

  let xmlResponse;
  let callStatus;

  if (activeNow && hasAudioFile) {
    const audioUrl = `${baseUrl}/audio/${encodeURIComponent(audioFilename)}`;
    xmlResponse = [
      '<?xml version="1.0" encoding="UTF-8"?>',
      '<Response>',
      `  <Play>${escapeXml(audioUrl)}</Play>`,
      '  <Hangup/>',
      '</Response>'
    ].join('\n');
    callStatus = 'played_audio';
  } else if (activeNow && store.schedule.messageText) {
    xmlResponse = [
      '<?xml version="1.0" encoding="UTF-8"?>',
      '<Response>',
      `  <Speak>${escapeXml(store.schedule.messageText)}</Speak>`,
      '  <Hangup/>',
      '</Response>'
    ].join('\n');
    callStatus = 'played_tts_fallback';
  } else {
    xmlResponse = [
      '<?xml version="1.0" encoding="UTF-8"?>',
      '<Response>',
      '  <Speak>Hello. The person you are calling is currently unavailable. Please call again later. Goodbye.</Speak>',
      '  <Hangup/>',
      '</Response>'
    ].join('\n');
    callStatus = 'played_generic_unavailable';
  }

  const incomingRecord = {
    callUuid,
    callerNumber,
    toNumber,
    timestamp: new Date().toISOString(),
    duration: 0,
    status: callStatus,
    hangupCause: null,
    activityName: activeNow ? store.schedule.activityName : 'Inactive / Generic',
    mock: isMock
  };
  store.calls.unshift(incomingRecord);
  store.calls = store.calls.slice(0, 100);
  writeStore(store);
  syncCallToSupabase(incomingRecord);

  console.log(
    `[VOBIZ INCOMING] CallUUID=${callUuid} From=${callerNumber} To=${toNumber} Active=${activeNow} Status=${callStatus} Mock=${isMock}`
  );

  res.setHeader('Content-Type', 'application/xml; charset=utf-8');
  return res.status(200).send(xmlResponse);
}

app.post('/vobiz/incoming', handleVobizIncoming);
app.get('/vobiz/incoming', handleVobizIncoming);

// 9. Vobiz call status / hangup callback (hangup_url)
function handleVobizStatus(req, res) {
  const params = { ...(req.query || {}), ...(req.body || {}) };
  const callUuid = params.CallUUID || params.call_uuid;
  const duration = Number(params.Duration || params.duration || 0);
  const callStatus = params.CallStatus || params.call_status || params.Event || 'completed';
  const hangupCause = params.HangupCause || params.hangup_cause || null;

  const store = readStore();
  if (callUuid) {
    let record = store.calls.find((c) => c.callUuid === callUuid);
    if (record) {
      record.duration = Number.isFinite(duration) ? duration : record.duration;
      record.status = callStatus;
      record.hangupCause = hangupCause;
    } else {
      record = {
        callUuid,
        callerNumber: params.From || 'Unknown',
        toNumber: params.To || '',
        timestamp: new Date().toISOString(),
        duration: Number.isFinite(duration) ? duration : 0,
        status: callStatus,
        hangupCause,
        activityName: store.schedule.activityName,
        mock: String(req.get('x-mock-vobiz') || '').toLowerCase() === 'true'
      };
      store.calls.unshift(record);
    }
    writeStore(store);
    syncCallToSupabase(record);
  }

  console.log(
    `[VOBIZ STATUS] CallUUID=${callUuid || 'n/a'} Status=${callStatus} Duration=${duration}s Cause=${hangupCause || 'n/a'}`
  );
  return res.status(200).json({ ok: true });
}

app.post('/vobiz/status', handleVobizStatus);
app.get('/vobiz/status', handleVobizStatus);

// 10. Local call history
app.get('/calls', (_req, res) => {
  const store = readStore();
  res.json({
    count: store.calls.length,
    calls: store.calls
  });
});

app.listen(PORT, () => {
  console.log(`CallReminder Vobiz backend listening on http://localhost:${PORT}`);
  console.log(`Incoming webhook path: /vobiz/incoming`);
  console.log(`Status callback path:  /vobiz/status`);
});
