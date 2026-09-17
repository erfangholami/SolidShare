# App access

*Part of the [Solid Share documentation set](README.md).*

Solid Share is the **host app** for the Solid ecosystem on Android. Other apps do not sign in to a
pod themselves: they depend on the `client` library from AndroidSolidServices, bind to the services
Solid Share exports, and reach the user's pod through them. Solid Share holds the accounts, the
tokens and the keys; the other app receives results and never sees a credential.

What each app may do is a **grant the user gave it**: an access level on a set of targets, for one
account. Every call that arrives over the binder is checked against that grant before it touches
the pod.

The libraries own the wire, the binders and the policy. That half is documented at
[androidsolidservices.erfangholami.com/build/app-access](https://androidsolidservices.erfangholami.com/build/app-access/).
This page is the app's half: the services, the store, the consent screen and the Apps tab.

## 1. Pod shape

**None, by design.** A grant is a device-local decision about an app on this phone, so nothing
about it is written to the pod.

That is a deliberate boundary. The pod's own access control — WAC and ACP, which the
[sharing feature](share.md) writes — answers "who may reach this resource", where *who* is a
person, identified by a WebID that any client of theirs can present. An app grant answers a
different question: "which app on this device may act as me". The app is not a separate identity
on the pod; it acts as the user, with the user's tokens. Recording that in an on-pod policy would
publish the list of apps a person installed, and could not be enforced by a server that never sees
which app made a request.

The consequence to keep in mind: grants do not follow the user to another device, and reinstalling
Solid Share clears them. Both are correct. Approving an app again is one tap, and an app that was
approved on a phone the user no longer owns should not keep access.

## 2. Surface

```
ipc/                          the five bound services, and the package-removed receiver
presentation/apps/            the consent screen, the folder picker, the Apps tab, the manage page
data/repo/apps/               the grant repository and its lifecycle hook
```

### The services

Five classes in `ipc/`, each about twenty lines. They extend the host library's `HostService`,
inject the library manager they wrap plus the shared `AccessGuard`, and return the matching
binder. The binders themselves — every verb, every access check — belong to the library.

| Service | Action (`SolidHostContract`) | Wraps |
|---|---|---|
| `SolidShareAuthenticatorService` | `ACTION_AUTHENTICATOR` | the session and the caller's own grant |
| `SolidShareResourceService` | `ACTION_RESOURCES` | `SolidResourceManager` |
| `SolidShareDataModulesService` | `ACTION_DATA_MODULES` | the contacts and tickets modules |
| `SolidShareSharingService` | `ACTION_SHARING` | `SharingManager` |
| `SolidShareNotificationsService` | `ACTION_NOTIFICATIONS` | `NotificationsManager` |

They are declared `exported` with an intent filter and **no** `android:permission`. The grant is
the guard, and a custom permission would add nothing: any app can declare one.

**The services use the library managers directly, never the app's repositories.** A third-party
call is online-only. It is not cache-first, and a write from another app is never queued in the
[offline outbox](OFFLINE.md). This is a decision: the outbox exists so *this* app's user can keep
working on a train, and its entries are replayed when the app next runs. A queued write on behalf
of another app would complete invisibly, long after that app was told the call had returned, and
that app has no way to observe the queue. A third-party write therefore fails loudly when the
device is offline, which its caller can handle.

A bind from another app starts `SolidShareApplication`, which schedules the workers and reconciles
Android accounts as usual. `HostSession.awaitReady()` then holds each call until the authenticator
has finished loading, which is the asynchronous initialisation [AUTH.md](AUTH.md) warns about.

### The store

`AppGrantRepository` is a thin delegation over the library's `AppGrantStore`, built on the
preferences DataStore from `LocalModule`. Grants are one JSON list under a single key; a corrupt
value reads as no grants rather than throwing.

`AppGrantRepositoryImplementation` is also a `DataModuleLifecycle` with `moduleId = "apps"`, bound
`@IntoSet` in `AppAccessModule`. Its `clearCache(webId)` revokes every grant of that account, so
signing out drops app access through the same fan-out that clears contacts and tickets — nothing
in the auth code names this feature. `drain` is a no-op: a grant is never queued.

## 3. How it flows

```
 another app                Solid Share
 ───────────                ───────────
 AuthorizeWithSolid(request) ──► AppAuthorizeActivity
                                   ├─ CallerIdentity.of(activity)      who is asking
                                   ├─ AuthorizeProtocol.requestFrom    what they asked for
                                   ├─ the user picks the account, the level and the targets
                                   └─ AppGrantRepository.grant(...)    stored
                             ◄── RESULT_OK: webId + AppGrant

 any pod call ─────────────► SolidShare*Service → binder → AccessGuard
                                   ├─ caller resolves to a package (by UID)
                                   ├─ the account has a live session
                                   └─ ScopedAccessPolicy: the grant covers this verb
                                        ↓ no
                                      NotPermissionException, naming held vs needed
```

### The consent screen

`AppAuthorizeActivity` is an activity, not a route, because the caller starts it **for a result**.
It refuses to run when it was not: Android names the calling package only in that case, and a
grant recorded against a caller it cannot name would be a grant for whoever asked next.

It shows four things, in the order the user needs them:

1. **Who is asking** — the caller's icon and label from `PackageManager`, and the request's
   `reason` when it sent one.
2. **Which account** — the logged-in accounts as `AccountRow`s, the active one preselected, plus
   `AddAccountRow`. Adding an account launches `MainActivity` with `EXTRA_ADD_ACCOUNT`, which
   routes to the login screen; the account list is live, so the new account appears on return.
3. **What it may do** — View, Add, Edit or Full access, each with one line of explanation. The
   request's level is preselected and the user may narrow or widen it.
4. **Where** — the whole pod, or the folders and data modules the request named. A target can be
   removed; the last one cannot, because a grant that reaches nothing is a refusal with extra
   steps. **Add a folder** opens a picker that browses the chosen account's pod, so the user
   can widen a request to somewhere the app never asked for.

Requested paths are **storage-relative**, because at request time the app does not know the WebID
or the pod root. `AuthorizeProtocol.entriesFor` resolves each path against every storage root of
the chosen account, so one requested path can become several `Resource` entries, and switching the
account re-resolves them.

### The Apps tab

The Share page has a third tab, **Apps**, fed by `ShareViewModel.UiState.apps`. It observes the
repository for the active WebID, so it works with no connection and switches with the account.

A row carries the app's icon and label, its level as a chip, one line for the scope ("Whole pod",
a folder name, "2 folders", a module title), and when it was granted. The label and icon come from
`PackageManager` on every draw, never from the grant, so an app that rebrands in an update shows
its new name at once; `AppGrant.appLabel` is only the fallback for a package that has gone.
Uninstalling an app revokes its grants (see the table below), so a row marked **Not installed** is
that fallback: it appears when a grant outlived its package, and the user is the one who drops it.
The overflow opens **Manage access** and **Remove access**.

That lookup only works because the manifest declares `<queries>` for
`…action.SOLID_CLIENT`. Android 11 hides packages from one another, and the AndroidSolidServices
`client` SDK pointed one way only — a client could find the host, nothing let the host see a
client. Every app built on `client` 0.8.1 or later exports an inert marker service carrying that
action, and matching it here is what makes the lookup succeed. Visibility earned from an
interaction, such as the consent activity, is not kept: updating or reinstalling either app drops
it, which is why a live grant used to degrade to "not installed".

### The manage page

`AppAccessPage` is the same controls after the fact: the level rows, the target list with a remove
on each, **Add a folder** through the same picker, and a destructive **Remove access** behind a
confirmation. Removing the last target revokes the grant, for the same reason the consent
screen will not let it reach zero.

Every change writes immediately. There is no save button, and no draft: the user narrowing an
app's access wants it narrowed now, not after they remember to confirm.

## 4. Offline and failure behaviour

### The folder picker

`FolderPicker` browses one account's pod and returns a container. It lists **containers only**:
a grant on a folder covers its subtree, and a single file is a rare enough target that it is not
worth a second mode. The breadcrumb runs from the storage root, and the up control stops there
rather than walking off the account. A folder the user cannot list reports the failure instead
of showing the previous folder's contents, which would invite granting the wrong place.

| Situation | What happens |
|---|---|
| Device offline, user opens the Apps tab | Works. Grants are local. |
| Device offline, another app calls | The check runs locally and passes or fails as usual; the pod call then fails as any network call does, and the calling app sees a transport error. |
| The grant store is unreadable | It reads as no grants, so every third-party call is refused and the Apps tab is empty. Refusing is the safe direction. |
| The account's session expired | The guard fails before the policy, with `SOLID_NOT_LOGGED_IN`, so the calling app is told to send the user back to sign in rather than that it lacks permission. |
| The user revokes while a call is in flight | That call finishes; the next one is refused. Nothing is cached in the calling app's process. |
| The calling app is uninstalled | `AppRemovedReceiver` revokes every grant that package held. An update replacing the package is ignored, so a normal upgrade keeps its access. |

Failures inside the app's own screens go through the [error layer](ERRORS.md) as
`LOAD_APP_ACCESS`, `CHANGE_APP_ACCESS` and `REVOKE_APP_ACCESS`. A DataStore failure classifies as
the existing local-storage cause; no new `AppError` variant was needed.

## 5. Extension points

- **A new data module.** A module that implements `SharedEntityUi` sets `moduleId`, and both the
  consent screen and the Apps tab can then name and illustrate a grant on it through
  `SharedEntityRegistry.forModule`. Nothing in `presentation/apps/` names a module, which is what
  the architecture rule about generic presentation enforces.
- **Picking a single file.** The picker returns containers. A grant on one resource is already in
  the model, so this is a mode in the picker rather than anything deeper.
- **A second host.** Nothing here assumes Solid Share is the only one, but the client library
  decides: it resolves the host by package *and* checks its signing key, so a second host means
  adding both to the SDK. That is deliberate — a host cannot enrol itself — and it is why the
  work was left undone rather than built speculatively: two hosts also split the user's accounts
  across two apps.

## 6. Tests

| Test | Proves |
|---|---|
| `AppGrantRepositoryTest` | Grants are per account, granting again replaces, revoke removes one app, and signing out clears that account's grants through the lifecycle hook |
| `AppAuthorizeViewModelTest` | The default request, narrowing the level, dropping a target, path resolution against two storage roots, and that what is written is what the user chose rather than what the app asked for |
| `ShareViewModelAppsTest` | The Apps tab follows the active account, a new grant reaches it without a reload, and an unreadable store leaves it empty rather than breaking the Share page |
| `FolderPickerViewModelTest` | The picker opens the storage root, lists containers only, builds the breadcrumb, stops going up at the root, and reports a folder it cannot list |
| `ArchitectureTest` | `ipc/` may not import the library's error types, like every other non-data package |
| The library's own suites | The verb table, the policy matrix and every binder's guard — `host` covers these, so the app does not repeat them |

Manual, on a device, recorded in [TESTING.md](TESTING.md): the sample app authorizes with a folder
scope, a call outside the scope fails with `NotPermissionException`, the Apps tab shows the grant,
revoking makes the next call fail, and signing out empties the tab.

## 7. Specifications

- **[Solid Protocol](https://solidproject.org/TR/protocol)** — the pod authenticates the *user*,
  through the credentials Solid Share holds. There is no place in the protocol for "which app on
  the user's device made this request", which is why an app grant is enforced here and not there.
- **[Solid-OIDC](https://solidproject.org/TR/oidc)** — the client identity in the token is Solid
  Share's, for every app that goes through it. An app's own identity never reaches the provider.
- **[Web Access Control](https://solidproject.org/TR/wac)** and
  **[Access Control Policy](https://solidproject.org/TR/acp)** — what the [sharing](share.md)
  feature writes, and what an app grant is *not*. ACP can match on a client, but doing so would
  require the pod to trust a client identifier a device-local grant does not have, and would leak
  the user's installed apps into their pod.
- **[Solid Application Interoperability](https://solidproject.org/TR/sai)** — the specification
  that does model per-application access, through on-pod authorization agents and data
  registrations. It is a much larger commitment than this feature, and adopting it would be a
  separate decision; the shape here (level × target) is deliberately close enough to its access
  modes and data grants that it could be mapped later.
