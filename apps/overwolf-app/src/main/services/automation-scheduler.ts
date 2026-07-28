import type { WorldId } from '@mc-cloudsave/domain-core';

import type { GameSessionMonitor } from './session-monitor.js';
import type { SyncCoordinator } from './sync-coordinator.js';
import type { WorldCatalog } from './world-catalog.js';

export class AutomationScheduler {
  private readonly active = new Map<WorldId, boolean>();
  private timer: NodeJS.Timeout | null = null;

  public constructor(
    private readonly catalog: WorldCatalog,
    private readonly sessions: GameSessionMonitor,
    private readonly sync: SyncCoordinator
  ) {}

  public start(): void {
    if (this.timer) return;
    this.timer = setInterval(() => void this.poll(), 10_000);
    this.timer.unref();
  }

  private async poll(): Promise<void> {
    // Only inspect worlds already discovered while the user was managing them.
    // This avoids a background directory scan of an unknown active world.
    for (const world of this.catalog.listKnownWorlds()) {
      if (!world.syncEnabled) continue;
      const isActive = await this.sessions.isWorldActive(world.path);
      const wasActive = this.active.get(world.id) ?? false;
      this.active.set(world.id, isActive);
      if (wasActive && !isActive) await this.sync.runNow(world.id);
    }
  }
}
