# Server identity and forwarding-client detection

IRC uses the server-facing player UUID independently of Minecraft's local connection profile. The connection/player object is never rewritten. This supports proxies that create an offline local identity while forwarding another player's remote session.

## Usage

- .irc identity: show local profile, selected server profile, detection state and candidate count.
- .irc identity auto: discard the manual choice and restart observation using fresh packets.
- .irc identity list: list up to 30 roster profiles; click a row to fill the selection command. Name completion covers the full roster.
- .irc identity set <name or UUID>: select one exact profile from the current roster. Chinese names are accepted. Duplicate names require UUID selection.

A confirmed forwarding client prints 已识别到：NativeBox in chat once per network connection. Each detector defines its own RGB displayColor(); only the entry-method name is colored in both the announcement and .irc identity. The announcement text 已识别到： keeps its default gray color. NativeBox uses pink (#FF80AB); detectors without an override default to gray (#AAAAAA). The identity snapshot keeps each method's name and color separately, so multiple recognized methods retain their individual colors. A MOTD hint alone does not print a detection message. Recognizing the proxy and resolving the player's identity are separate decisions: a recognized proxy can still have several identity candidates.

IRC presence is empty while a suspected proxy's identity is unresolved. It is republished when identity resolves, when manually selected, and when IRC reconnects. Configuration/login resets suspend active mappings, retaining a previously confirmed identity only as a candidate on the same network connection and local UUID. One fresh, unique original/alias pair can reconfirm that candidate; new UUIDs still require two distinct observations. Disconnect or a changed local UUID discards remembered identities. Ordinary dimension respawns keep the connection identity. A removed manual selection remains unresolved until selected again or automatic mode is requested.

## NativeBox evidence

NativeBox logs the joining name and generates its OfflinePlayer UUID. It forwards the real player-info packet, then appends a single update for the local alias, copying selected fields and forcing the alias to be unlisted.

The detector requires an offline local profile, an unlisted local alias, adjacent player-info updates within one second, equal action sets, and matching transmitted fields. It ignores profile/UUID/listed because NativeBox intentionally replaces those fields. ADD_PLAYER aliases must have the local name and empty properties. It excludes candidates already represented by a different player entity in the current level.

Two distinct matching signatures establish the forwarding-client fingerprint. Automatic identity additionally requires two distinct observations that each uniquely select the same remote UUID. Repeated identical updates do not add evidence. Ambiguous observations cannot establish a new identity; an established identity can remain through an update shared by multiple candidates if it still matches. A contradictory update or a separately spawned candidate invalidates it.

These are heuristic observations, not an authenticated identity mapping. Shared/default values can leave identity unresolved, and there is no measured accuracy claim. Observation may wait for subsequent latency or other player-info updates. Direct sessions without proxy evidence retain their ordinary connection identity. Manual selection is the fallback.

## Adding detectors

Implement dev.southside.manager.identity.ServerIdentityDetector and add its per-session factory to ServerIdentityManager.DETECTORS. Keep protocol-specific state inside that detector. Hooks run on the game thread after vanilla applies roster changes.

- name(): stable display name used for chat and diagnostic status.
- displayColor(): RGB color for this entry method's name in the chat announcement and identity status. Override it alongside name(); no manager or command changes are needed to assign another detector its own color.
- suspected(): optional hint that suppresses publishing an unrelated local alias; it does not prove detection.
- resume(): optionally accept a previously confirmed identity on the same transport and local UUID. Do not publish it until new protocol evidence corroborates it.
- onPlayerInfo(): return null for no new evidence, otherwise Detection(detected, profile, candidates). A null profile means unresolved.
- onPlayerRemoved()/onPlayerAdded(): invalidate evidence when the observed world contradicts it.

ServerIdentityManager owns announcements, manual selection, lifecycle cleanup, conflict handling and IRC publication. Multiple confirmed detectors reporting different UUIDs leave identity unresolved. Do not make detectors rewrite Minecraft profiles or send IRC packets directly.

## Verification

The first implementation compiled and packaged with the existing Java 25/NeoForge Gradle build. The user's November 29 runtime log subsequently confirmed the NativeBox chat announcement and automatic resolution of the same real profile at 12:46:38 and 12:47:39. Configuration transitions and an explicit rescan cleared active mappings; a later manual selection succeeded. This verifies that detection can work on the actual proxy, not universal accuracy or mutual IRC protection.

Follow-up fixes revalidate known identities after configuration transitions. NameProtect and watermark behavior remain unchanged at the user's request; the identity change event and name-rule cache modifications were removed. The remaining changes passed the Java 25 offline Gradle build (55 tasks, 2 executed) on November 29. Packaging inspection confirmed all 20 relevant top-level and nested classes match their compiled files by SHA-256, and the removed identity event and name-rule holder classes are absent from the JAR. NameProtectManager and WatermarkHud match HEAD. Live verification of identity revalidation still requires loading the new JAR. No test code or test dependencies were added.

The per-entry-method color change passed the Java 25 offline Gradle build (55 tasks, 2 executed). All 10 relevant detector, identity-snapshot and command classes in the JAR match the compiled outputs by SHA-256. Chat styling was inspected in source; the new colors have not yet been visually verified in a running game.
