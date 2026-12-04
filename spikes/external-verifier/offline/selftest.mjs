import fs from 'node:fs';
import * as vc from '@digitalbazaar/vc';
import {Ed25519Signature2020} from '@digitalbazaar/ed25519-signature-2020';
import {Ed25519VerificationKey2020} from '@digitalbazaar/ed25519-verification-key-2020';
import {securityLoader} from '@digitalbazaar/security-document-loader';
const did = 'did:web:issuer.example.test';
const key = await Ed25519VerificationKey2020.generate({controller: did, id: did + '#key-0'});
const vm = {id: key.id, type: 'Ed25519VerificationKey2020', controller: did, publicKeyMultibase: key.publicKeyMultibase};
const good = {'@context': ['https://www.w3.org/ns/did/v1', 'https://w3id.org/security/suites/ed25519-2020/v1'], id: did, verificationMethod: [vm], assertionMethod: [vm.id]};
const inji = {...good, assertionMethod: [did], authentication: [did]};   // Certify DIDDocumentUtil.java:62-63 shape
fs.writeFileSync('did-good.json', JSON.stringify(good)); fs.writeFileSync('did-inji.json', JSON.stringify(inji));
const base = securityLoader().build();
const loader = async (u) => u.startsWith(did) ? {document: u.includes('#') ? {'@context':'https://w3id.org/security/suites/ed25519-2020/v1',...vm} : good, documentUrl: u} : base(u);
const credential = {'@context': ['https://www.w3.org/2018/credentials/v1', 'https://w3id.org/security/suites/ed25519-2020/v1'],
  type: ['VerifiableCredential'], issuer: did, issuanceDate: '2026-12-04T00:00:00Z',
  credentialSubject: {id: 'did:example:holder'}};
const signed = await vc.issue({credential, suite: new Ed25519Signature2020({key}), documentLoader: loader});
const tampered = structuredClone(signed); tampered.credentialSubject.id = 'did:example:other';
fs.writeFileSync('vc.json', JSON.stringify(signed)); fs.writeFileSync('vc-tampered.json', JSON.stringify(tampered));
fs.writeFileSync('vp-export.json', JSON.stringify([{request_id:'req_test', vp_token: JSON.stringify({'@context':['https://www.w3.org/2018/credentials/v1'], type:['VerifiablePresentation'], holder:'did:jwk:x', verifiableCredential:[signed], proof:{type:'JsonWebSignature2020'}})}, {request_id:'req_sd', vp_token:'eyJhbGciOi.x.y~abc~'}]));
console.log('fixtures ok');
