`did.json` here is written by `stack.ps1 did-conformant` and served only while that mode is active.
It is rebuilt from Certify's live DID document each time, so it follows key changes after `reset-keys`
as long as the command is run again.
