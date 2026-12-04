// Offline external verification (D-03 complement): checks ldp_vc credentials and VPs exported from
// Inji Verify with an independent implementation (Digital Bazaar vc / jsonld-signatures).
//
// Usage: node verify.mjs <export.json> [--did-doc <did.json>] [--out <report.json>]
//   <export.json>  vp_submission export (array of rows with vp_token), a single VP, or a single VC.
//   --did-doc      local copy of the issuer DID document, used instead of fetching did:web.
//
// For each credential: (1) STRICT, the library's normal check (signature plus assertionMethod
// relationship in the issuer DID document); (2) RELATIONSHIP-FIXED, the same check against a copy of
// the DID document whose assertionMethod lists the verification-method id. Strict fails and fixed
// passes means the D-07 non-conformance alone caused the rejection.
import fs from 'node:fs';
import * as vc from '@digitalbazaar/vc';
import {Ed25519Signature2020} from '@digitalbazaar/ed25519-signature-2020';
import {securityLoader} from '@digitalbazaar/security-document-loader';

const args = process.argv.slice(2);
const opt = (n) => { const i = args.indexOf(n); return i >= 0 ? args[i + 1] : undefined; };
const input = args[0];
if (!input) { console.error('usage: node verify.mjs <export.json> [--did-doc did.json] [--out report.json]'); process.exit(2); }
// PowerShell's Set-Content -Encoding utf8 writes a byte-order mark; JSON.parse rejects it.
const readJson = (f) => JSON.parse(fs.readFileSync(f, 'utf8').replace(/^\uFEFF/, ''));
const localDid = opt('--did-doc') ? readJson(opt('--did-doc')) : null;
const outFile = opt('--out');

const fetched = {};          // url -> document, for the report
const base = securityLoader().build();

async function getJson(url) {
  if (fetched[url]) return fetched[url];
  const r = await fetch(url, {headers: {accept: 'application/did+json, application/ld+json, application/json'}});
  if (!r.ok) throw new Error(`HTTP ${r.status} for ${url}`);
  const j = await r.json();
  fetched[url] = j;
  return j;
}

function didWebUrl(did) {
  const parts = did.slice('did:web:'.length).split(':').map(decodeURIComponent);
  const host = parts.shift();
  return parts.length ? `https://${host}/${parts.join('/')}/did.json` : `https://${host}/.well-known/did.json`;
}

function makeLoader(didOverride) {
  return async (url) => {
    if (url.startsWith('did:web:')) {
      const [did, frag] = url.split('#');
      let doc = didOverride?.[did] ?? (localDid && localDid.id === did ? localDid : await getJson(didWebUrl(did)));
      if (!frag) return {contextUrl: null, documentUrl: url, document: doc};
      const vm = (doc.verificationMethod || []).find(m => m.id === url || m.id === '#' + frag);
      if (!vm) throw new Error(`verification method ${url} not in DID document`);
      const ctx = vm.type === 'Ed25519VerificationKey2020' ? 'https://w3id.org/security/suites/ed25519-2020/v1' : (doc['@context'] || 'https://www.w3.org/ns/did/v1');
      return {contextUrl: null, documentUrl: url, document: {'@context': ctx, ...vm, id: url}};
    }
    try { return await base(url); }
    catch (e) {
      if (!/^https?:/.test(url)) throw e;
      return {contextUrl: null, documentUrl: url, document: await getJson(url)};   // custom contexts (e.g. the FarmerCredential context)
    }
  };
}

// Copy of the issuer DID document with assertionMethod/authentication listing the VM ids.
function relationshipFixed(doc) {
  const ids = (doc.verificationMethod || []).map(m => m.id);
  return {...doc, assertionMethod: ids, authentication: ids};
}

function errText(r) {
  const e = r?.error;
  if (!e) return null;
  const list = e.errors || [e];
  return list.map(x => x.message || String(x)).join(' | ');
}

function collect(json) {
  const rows = Array.isArray(json) ? json : [json];
  const items = [];
  for (const row of rows) {
    let tok = row.vp_token ?? row;
    const id = row.request_id || '(file)';
    if (typeof tok === 'string') {
      const s = tok.trim();
      if (s.startsWith('[') || s.startsWith('{')) tok = JSON.parse(s);
      else { items.push({id, kind: 'non-ldp', note: s.includes('~') ? 'SD-JWT presentation, out of scope for this script' : 'compact JWT, out of scope'}); continue; }
    }
    for (const t of (Array.isArray(tok) ? tok : [tok])) {
      if (typeof t === 'string') { items.push({id, kind: 'non-ldp', note: 'SD-JWT or JWT, out of scope for this script'}); continue; }
      const types = [].concat(t.type || []);
      if (types.includes('VerifiablePresentation')) items.push({id, kind: 'vp', doc: t});
      else if (types.includes('VerifiableCredential')) items.push({id, kind: 'vc', doc: t});
    }
  }
  return items;
}

async function checkCredential(cred) {
  const res = {issuer: typeof cred.issuer === 'string' ? cred.issuer : cred.issuer?.id,
               proofType: cred.proof?.type, verificationMethod: cred.proof?.verificationMethod};
  if (res.proofType !== 'Ed25519Signature2020') { res.strict = res.fixed = `skipped: proof type ${res.proofType} not configured`; return res; }
  const suite = new Ed25519Signature2020();
  const strict = await vc.verifyCredential({credential: cred, suite, documentLoader: makeLoader()});
  res.strict = strict.verified ? 'VERIFIED' : 'FAILED: ' + errText(strict);
  if (res.issuer?.startsWith('did:web:')) {
    const did = res.issuer;
    const doc = localDid && localDid.id === did ? localDid : await getJson(didWebUrl(did));
    res.didAssertionMethod = doc.assertionMethod;
    const fixed = await vc.verifyCredential({credential: cred, suite: new Ed25519Signature2020(), documentLoader: makeLoader({[did]: relationshipFixed(doc)})});
    res.fixed = fixed.verified ? 'VERIFIED' : 'FAILED: ' + errText(fixed);
  }
  if (res.strict !== 'VERIFIED' && res.fixed === 'VERIFIED') res.reading = 'signature valid; rejected only because assertionMethod does not reference the verification method (D-07)';
  else if (res.strict === 'VERIFIED') res.reading = 'accepted by the independent verifier';
  else res.reading = 'rejected for a reason other than D-07; see errors';
  return res;
}

const items = collect(readJson(input));
const report = {tool: 'digitalbazaar vc ' + JSON.parse(fs.readFileSync(new URL('./node_modules/@digitalbazaar/vc/package.json', import.meta.url))).version,
                input, when: new Date().toISOString(), results: []};
for (const it of items) {
  if (it.kind === 'non-ldp') { report.results.push({request_id: it.id, kind: it.kind, note: it.note}); continue; }
  const creds = it.kind === 'vp' ? [].concat(it.doc.verifiableCredential || []) : [it.doc];
  const entry = {request_id: it.id, kind: it.kind};
  if (it.kind === 'vp') {
    entry.vpProofType = [].concat(it.doc.proof || []).map(p => p.type);
    entry.vpHolder = it.doc.holder;
    entry.vpProof = entry.vpProofType.includes('JsonWebSignature2020')
      ? 'not checked: JsonWebSignature2020 (W3C discontinued draft) is not implemented by this library'
      : 'not checked: VP proof check needs the verifier challenge; credential checks only';
  }
  entry.credentials = [];
  for (const c of creds) {
    try { entry.credentials.push(await checkCredential(c)); }
    catch (e) { entry.credentials.push({error: e.message}); }
  }
  report.results.push(entry);
}
report.fetchedDocuments = Object.keys(fetched);
const text = JSON.stringify(report, null, 2);
if (outFile) fs.writeFileSync(outFile, text);
console.log(text);
