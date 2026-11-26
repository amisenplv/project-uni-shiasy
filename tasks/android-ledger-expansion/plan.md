# Android ledger expansion

Keep nullable entry metadata compatible with existing dated records. Store time as a local civil minute with no timezone conversion. Keep odometer readings in their existing linked table and derive fuel unit cost from stored rials and milliliters. Preserve the insurance category key so reports keep counting old and new policies through the same expense path.

A dedicated policy needs an atomic entry and reminder update before scheduling side effects. Vehicle photos use persisted Photo Picker read grants, with URIs kept in the local database and excluded from portable JSON. Use the existing bottom-navigation history destination as the timeline. Sort by civil date, recorded time, then the existing creation-time and ID tie-breakers. Continue to support manual Gregorian model entry for existing vehicles.
