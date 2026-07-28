import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useEffect, useMemo, useState } from 'react';

import type { AppConfig, SyncProgress } from '@mc-cloudsave/domain-core';
import { useUiStore } from './store';

export function App() {
  const queryClient = useQueryClient();
  const { selectedInstallationId, setSelectedInstallationId, logs, appendLog } = useUiStore();
  const [selectedWorldId, setSelectedWorldId] = useState<string | null>(null);
  const [duplicateTarget, setDuplicateTarget] = useState('');
  const [restoreTarget, setRestoreTarget] = useState('');
  const [progress, setProgress] = useState<SyncProgress | null>(null);
  const [settingsDraft, setSettingsDraft] = useState<AppConfig | null>(null);

  useEffect(() => window.mcCloudSave.system.onLog(appendLog), [appendLog]);
  useEffect(() => window.mcCloudSave.sync.onProgress((value) => {
    setProgress(value);
    void queryClient.invalidateQueries({ queryKey: ['sync-status'] });
    if (value.state === 'idle') {
      void queryClient.invalidateQueries({ queryKey: ['snapshots', value.worldId] });
      void queryClient.invalidateQueries({ queryKey: ['usage'] });
    }
  }), [queryClient]);

  const installations = useQuery({
    queryKey: ['installations'],
    queryFn: window.mcCloudSave.installations.list
  });
  useEffect(() => {
    if (!selectedInstallationId && installations.data?.[0]) {
      setSelectedInstallationId(installations.data[0].id);
    }
  }, [installations.data, selectedInstallationId, setSelectedInstallationId]);

  const worlds = useQuery({
    queryKey: ['worlds', selectedInstallationId],
    queryFn: async () => await window.mcCloudSave.worlds.list(selectedInstallationId ?? ''),
    enabled: Boolean(selectedInstallationId)
  });
  const selectedWorld = useMemo(
    () => worlds.data?.find((world) => world.id === selectedWorldId) ?? null,
    [selectedWorldId, worlds.data]
  );
  const snapshots = useQuery({
    queryKey: ['snapshots', selectedWorldId],
    queryFn: async () => await window.mcCloudSave.snapshots.list(selectedWorldId ?? ''),
    enabled: Boolean(selectedWorldId)
  });
  const usage = useQuery({ queryKey: ['usage'], queryFn: window.mcCloudSave.snapshots.usage });
  const syncStatus = useQuery({ queryKey: ['sync-status'], queryFn: async () => await window.mcCloudSave.sync.status() });
  const account = useQuery({ queryKey: ['account'], queryFn: window.mcCloudSave.account.get });
  const settings = useQuery({ queryKey: ['settings'], queryFn: window.mcCloudSave.settings.get });
  useEffect(() => {
    if (settings.data) setSettingsDraft(settings.data);
  }, [settings.data]);

  const refreshWorlds = async () => {
    await queryClient.invalidateQueries({ queryKey: ['worlds', selectedInstallationId] });
  };
  const createSnapshot = useMutation({
    mutationFn: async () => {
      if (!selectedWorldId) throw new Error('Select a world first');
      return await window.mcCloudSave.snapshots.create(selectedWorldId, 'Manual snapshot');
    },
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['snapshots', selectedWorldId] });
      await queryClient.invalidateQueries({ queryKey: ['usage'] });
    }
  });
  const duplicate = useMutation({
    mutationFn: async () => {
      if (!selectedWorldId || !duplicateTarget) throw new Error('Choose a world and copy name');
      return await window.mcCloudSave.worlds.duplicate(selectedWorldId, duplicateTarget);
    },
    onSuccess: refreshWorlds
  });
  const runSync = useMutation({
    mutationFn: async () => {
      if (!selectedWorldId) throw new Error('Select a world first');
      return await window.mcCloudSave.sync.runNow(selectedWorldId);
    }
  });

  return (
    <main className="app">
      <header className="topbar">
        <div>
          <h1>MC Cloud Save</h1>
          <p>Safe, incremental Minecraft Java world history</p>
        </div>
        <div className="status">
          <span className={`dot ${syncStatus.data?.configured ? 'online' : ''}`} />
          {account.data ? account.data.displayName ?? account.data.email ?? 'Cloud account' : 'Guest mode'}
        </div>
      </header>

      <section className="notice">
        <span>{syncStatus.data?.configured
          ? `Cloud sync is ${syncStatus.data.state}.`
          : 'Guest mode is fully offline. Configure the Azure service and sign in to enable cloud transfers.'}</span>
        {!account.data && settingsDraft?.externalIdClientId && (
          <button onClick={async () => {
            await window.mcCloudSave.account.beginSignIn();
            await queryClient.invalidateQueries({ queryKey: ['account'] });
            await queryClient.invalidateQueries({ queryKey: ['sync-status'] });
          }}>Sign in with passwordless email or Overwolf</button>
        )}
      </section>

      <section className="grid">
        <article className="panel">
          <div className="panel-title">
            <h2>Installations</h2>
            <button onClick={async () => {
              await window.mcCloudSave.installations.addCustomRoot('curseforge');
              await queryClient.invalidateQueries({ queryKey: ['installations'] });
            }}>Add CurseForge root</button>
          </div>
          <select
            value={selectedInstallationId ?? ''}
            onChange={(event) => {
              setSelectedInstallationId(event.target.value);
              setSelectedWorldId(null);
            }}
          >
            <option value="">Select installation</option>
            {installations.data?.map((installation) => (
              <option key={installation.id} value={installation.id}>
                {installation.name} · {installation.launcher}
              </option>
            ))}
          </select>
          <h3>Worlds</h3>
          <ul className="list">
            {worlds.data?.map((world) => (
              <li key={world.id}>
                <button
                  className={selectedWorldId === world.id ? 'active' : ''}
                  onClick={() => {
                    setSelectedWorldId(world.id);
                    setDuplicateTarget(`${world.name} - Copy`);
                    setRestoreTarget(`${world.name} - Restored`);
                  }}
                >
                  <strong>{world.name}</strong>
                  <small>{world.minecraftVersion} · {formatBytes(world.sizeBytes)}</small>
                </button>
              </li>
            ))}
          </ul>
          {!worlds.isLoading && worlds.data?.length === 0 && <p className="muted">No valid worlds found.</p>}
        </article>

        <article className="panel">
          <h2>World manager</h2>
          {selectedWorld ? (
            <>
              <dl>
                <dt>Name</dt><dd>{selectedWorld.name}</dd>
                <dt>Folder</dt><dd>{selectedWorld.directoryName}</dd>
                <dt>Mode</dt><dd>{selectedWorld.gameMode}</dd>
                <dt>Last played</dt><dd>{formatDate(selectedWorld.lastPlayedAt ?? selectedWorld.updatedAt)}</dd>
                <dt>Identity</dt><dd>{selectedWorld.managed ? 'Managed UUID' : 'Assigned at first snapshot'}</dd>
                {selectedWorld.modpack && <><dt>Modpack</dt><dd>{selectedWorld.modpack.name}</dd></>}
              </dl>
              <label className="toggle">
                <input
                  type="checkbox"
                  checked={selectedWorld.syncEnabled}
                  onChange={async (event) => {
                    await window.mcCloudSave.worlds.setSyncEnabled(selectedWorld.id, event.target.checked);
                    await refreshWorlds();
                  }}
                />
                Enable guarded automatic sync
              </label>
              <div className="row">
                <button onClick={() => createSnapshot.mutate()} disabled={createSnapshot.isPending}>Create snapshot</button>
                <button onClick={() => runSync.mutate()} disabled={runSync.isPending}>Sync now</button>
                <button onClick={async () => await window.mcCloudSave.worlds.openLocation(selectedWorld.id)}>Open folder</button>
              </div>
              <div className="row">
                <input value={duplicateTarget} onChange={(event) => setDuplicateTarget(event.target.value)} />
                <button onClick={() => duplicate.mutate()} disabled={!duplicateTarget}>Duplicate</button>
              </div>
              {progress?.worldId === selectedWorld.id && (
                <div className="progress">
                  <progress value={progress.completedBytes} max={Math.max(1, progress.totalBytes)} />
                  <span>{progress.message ?? progress.state}</span>
                  {progress.state !== 'idle' && <button onClick={async () => await window.mcCloudSave.sync.cancel(progress.operationId)}>Cancel</button>}
                </div>
              )}
            </>
          ) : <p className="muted">Select a world to inspect, duplicate, snapshot, or sync it.</p>}
        </article>

        <article className="panel">
          <h2>Snapshot history</h2>
          <p className="muted">
            Local content store: {formatBytes(usage.data?.usedBytes ?? 0)} / {formatBytes(usage.data?.limitBytes ?? 0)}
          </p>
          <ul className="list snapshots">
            {snapshots.data?.map((snapshot) => (
              <li key={snapshot.id}>
                <div>
                  <strong>{snapshot.label ?? 'Snapshot'}</strong>
                  <small>{formatDate(snapshot.createdAt)} · {snapshot.objectCount} files</small>
                </div>
                <div className="row compact">
                  <button onClick={async () => {
                    await window.mcCloudSave.snapshots.pin(snapshot.id, !snapshot.pinned);
                    await queryClient.invalidateQueries({ queryKey: ['snapshots', selectedWorldId] });
                  }}>{snapshot.pinned ? 'Unpin' : 'Pin'}</button>
                  <button onClick={async () => {
                    await window.mcCloudSave.snapshots.restoreAsCopy(snapshot.id, restoreTarget);
                    await refreshWorlds();
                  }}>Restore copy</button>
                </div>
              </li>
            ))}
          </ul>
          {selectedWorld && (
            <input value={restoreTarget} onChange={(event) => setRestoreTarget(event.target.value)} placeholder="Restored world name" />
          )}
        </article>
      </section>

      <section className="panel settings">
        <h2>Safety and startup</h2>
        {settingsDraft && (
          <div className="settings-grid">
            <label>
              Cloud API URL
              <input
                value={settingsDraft.cloudApiBaseUrl}
                onChange={(event) => setSettingsDraft({ ...settingsDraft, cloudApiBaseUrl: event.target.value })}
                placeholder="https://…azurewebsites.net/api"
              />
            </label>
            <label>
              External ID authority
              <input
                value={settingsDraft.externalIdAuthority}
                onChange={(event) => setSettingsDraft({ ...settingsDraft, externalIdAuthority: event.target.value })}
                placeholder="https://…ciamlogin.com/tenant"
              />
            </label>
            <label>
              External ID client ID
              <input
                value={settingsDraft.externalIdClientId}
                onChange={(event) => setSettingsDraft({ ...settingsDraft, externalIdClientId: event.target.value })}
              />
            </label>
            <label>
              API scope
              <input
                value={settingsDraft.externalIdApiScope}
                onChange={(event) => setSettingsDraft({ ...settingsDraft, externalIdApiScope: event.target.value })}
                placeholder="api://…/access_as_user"
              />
            </label>
            <label className="toggle">
              <input
                type="checkbox"
                checked={settingsDraft.autoStart}
                onChange={(event) => setSettingsDraft({ ...settingsDraft, autoStart: event.target.checked })}
              />
              Start at login and remain available for pre-session reconciliation
            </label>
            <label>
              Local snapshot cap (GB)
              <input
                type="number"
                min="1"
                value={Math.round(settingsDraft.localSnapshotCapBytes / 1024 ** 3)}
                onChange={(event) => setSettingsDraft({
                  ...settingsDraft,
                  localSnapshotCapBytes: Math.max(1, Number(event.target.value)) * 1024 ** 3
                })}
              />
            </label>
            <button onClick={async () => {
              const updated = await window.mcCloudSave.settings.selectSnapshotLocation();
              if (updated) setSettingsDraft(updated);
            }}>Choose snapshot storage</button>
            <button className="primary" onClick={async () => {
              const updated = await window.mcCloudSave.settings.update({
                cloudApiBaseUrl: settingsDraft.cloudApiBaseUrl,
                externalIdAuthority: settingsDraft.externalIdAuthority,
                externalIdClientId: settingsDraft.externalIdClientId,
                externalIdApiScope: settingsDraft.externalIdApiScope,
                cloudSyncEnabled: settingsDraft.cloudSyncEnabled,
                autoStart: settingsDraft.autoStart,
                localSnapshotCapBytes: settingsDraft.localSnapshotCapBytes,
                cloudPollIntervalMinutes: settingsDraft.cloudPollIntervalMinutes
              });
              setSettingsDraft(updated);
              await queryClient.invalidateQueries({ queryKey: ['sync-status'] });
              await queryClient.invalidateQueries({ queryKey: ['usage'] });
            }}>Save settings</button>
          </div>
        )}
      </section>

      {logs.length > 0 && <details className="panel logs"><summary>System log</summary><pre>{logs.join('\n')}</pre></details>}
    </main>
  );
}

function formatDate(value: string): string {
  return new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(value));
}

function formatBytes(value: number): string {
  if (!value) return '0 B';
  const units = ['B', 'KB', 'MB', 'GB', 'TB'];
  const index = Math.min(units.length - 1, Math.floor(Math.log(value) / Math.log(1024)));
  return `${(value / 1024 ** index).toFixed(index === 0 ? 0 : 1)} ${units[index]}`;
}
