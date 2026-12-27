// Fincket Report 1.0.0 | Google Apps Script V8
// Use an unshared, standalone script. Set both addresses only in your private copy.
const FINCKET_SENDER = '';
const FINCKET_RECIPIENT = '';
const SUBJECT = 'Fincket Report';
const WINDOW_MS = 24 * 60 * 60 * 1000;
const MAX_PER_DAY = 60;
const MAX_PER_MINUTE = 5;
const STATE_KEY = 'fincket_mail_window_v1';
const UUID_RE = /^[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}$/;

function mailbox_(address) {
  const email = address.trim().toLowerCase();
  // The primary Gmail address may be returned without dots.
  return email.endsWith('@gmail.com') ? email.split('@')[0].replace(/[.]/g, '') + '@gmail.com' : email;
}

function ready_() {
  const address = /^[a-zA-Z0-9._+-]+@[a-zA-Z0-9.-]+[.][a-zA-Z]{2,}$/;
  return address.test(FINCKET_SENDER) && address.test(FINCKET_RECIPIENT) &&
      mailbox_(Session.getEffectiveUser().getEmail()) === mailbox_(FINCKET_SENDER);
}

// Run this ONCE in the editor as the sender. It does not send an email.
function setupFincket() {
  if (!ready_()) throw new Error('Check the sender account and the two private address settings.');
  if (MailApp.getRemainingDailyQuota() < 1) throw new Error('No mail quota available.');
  PropertiesService.getScriptProperties().setProperty('fincket_enabled', 'yes');
  console.log('FINCKET READY');
}

function enabled_() {
  return ready_() && PropertiesService.getScriptProperties().getProperty('fincket_enabled') === 'yes';
}

function text_(value) {
  return ContentService.createTextOutput(value).setMimeType(ContentService.MimeType.TEXT);
}

// A browser visit is a safe setup check. No addresses, quota counts or messages are disclosed.
function doGet() {
  try { return text_(enabled_() ? 'FINCKET READY' : 'FINCKET OFF'); }
  catch (ignored) { return text_('FINCKET OFF'); }
}

function doPost(e) {
  const data = e && e.postData;
  if (!data || typeof data.contents !== 'string' || data.contents.length > 2050 ||
      Number(data.length) > 8192 || (data.type || '').split(';')[0].trim().toLowerCase() !== 'text/plain') {
    return text_('FINCKET/1 INVALID');
  }
  // Apps Script provides the POST body, not arbitrary HTTP headers.
  const lineEnd = data.contents.indexOf('\n');
  const header = data.contents.substring(0, lineEnd).trimEnd();
  const id = header.substring(10);
  const body = data.contents.substring(lineEnd + 1).trim();
  if (lineEnd < 0 || !header.startsWith('FINCKET/1 ') || !UUID_RE.test(id) ||
      !body || body.length > 2000 || body.indexOf('\u0000') !== -1) {
    return text_('FINCKET/1 INVALID');
  }
  const receipt = status => text_('FINCKET/1 ' + status + ' ' + id);
  let attempted = false;
  let lock;
  try {
    if (!enabled_()) return receipt('OFF');
    lock = LockService.getScriptLock();
    if (!lock.tryLock(5000)) return receipt('LIMITED');
    const store = PropertiesService.getScriptProperties();
    const now = Date.now();
    // Store only timestamps, randomised request fingerprints and acknowledgement states.
    const rows = JSON.parse(store.getProperty(STATE_KEY) || '[]').filter(row => now - row[0] < WINDOW_MS);
    const token = Utilities.base64EncodeWebSafe(Utilities.computeDigest(
        Utilities.DigestAlgorithm.SHA_256, id + '\n' + body, Utilities.Charset.UTF_8));
    const duplicate = rows.find(row => row[1] === token);
    if (duplicate) return receipt(duplicate[2] === 1 ? 'ACCEPTED' : 'UNCERTAIN');
    if (rows.length >= MAX_PER_DAY || rows.filter(row => now - row[0] < 60000).length >= MAX_PER_MINUTE ||
        MailApp.getRemainingDailyQuota() < 1) return receipt('LIMITED');

    // Reserve first. If the mail call or the final write fails, a retry cannot silently send twice.
    const entry = [now, token, 0];
    rows.push(entry);
    store.setProperty(STATE_KEY, JSON.stringify(rows));
    attempted = true;
    MailApp.sendEmail(FINCKET_RECIPIENT, SUBJECT, body);
    entry[2] = 1;
    store.setProperty(STATE_KEY, JSON.stringify(rows));
    return receipt('ACCEPTED');
  } catch (ignored) {
    // Avoid logging contact information or the original text.
    return receipt(attempted ? 'UNCERTAIN' : 'ERROR');
  } finally {
    if (lock && lock.hasLock()) lock.releaseLock();
  }
}
