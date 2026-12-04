import { PlayerPosition } from '@prisma/client';
import type {
  ProviderPlayerSeason,
  ProviderSquadPlayer,
} from './football-provider.js';
import { mergePlayers } from './club-sync.service.js';

const squadPlayer = (ref: string, name: string): ProviderSquadPlayer => ({
  ref,
  name,
  shirtNumber: 8,
  position: PlayerPosition.MIDFIELDER,
  photoUrl: `https://media.api-sports.io/football/players/${ref}.png`,
});

const seasonOf = (ref: string, apps: number[]): ProviderPlayerSeason => ({
  player: {
    ref,
    name: `Player ${ref}`,
    fullName: `Full ${ref}`,
    nationality: 'Spain',
    birthDate: new Date('2002-11-25T00:00:00Z'),
    birthPlace: 'Tegueste',
    heightCm: 174,
    weightKg: 68,
    photoUrl: null,
    injured: true,
    position: PlayerPosition.ATTACKER,
  },
  stats: apps.map((appearances, i) => ({
    competitionRef: `${140 + i}:2026`,
    competitionName: 'La Liga',
    competitionLogoUrl: null,
    appearances,
    starts: null,
    minutes: null,
    goals: null,
    assists: null,
    yellowCards: null,
    redCards: null,
    rating: null,
  })),
});

describe('mergePlayers (club sync)', () => {
  it('takes number, position, name and photo from the squad list and the bio from the season', () => {
    const [pedri] = mergePlayers(
      [squadPlayer('1', 'Pedri')],
      [seasonOf('1', [12])],
    );
    expect(pedri).toMatchObject({
      ref: '1',
      name: 'Pedri', // squad name, not "Player 1"
      shirtNumber: 8,
      position: PlayerPosition.MIDFIELDER, // the squad list wins
      photoUrl: 'https://media.api-sports.io/football/players/1.png',
      fullName: 'Full 1',
      heightCm: 174,
      injured: true,
      inSquad: true,
    });
    expect(pedri.stats).toHaveLength(1);
  });

  it('keeps a squad player without numbers yet, with an empty bio', () => {
    const [newcomer] = mergePlayers([squadPlayer('2', 'M. Catovic')], []);
    expect(newcomer).toMatchObject({
      inSquad: true,
      fullName: null,
      birthDate: null,
      injured: false,
      stats: [],
    });
  });

  it('keeps a former player who has numbers this season, out of the squad and without a number', () => {
    const merged = mergePlayers(
      [squadPlayer('1', 'Pedri')],
      [seasonOf('1', [12]), seasonOf('3', [2]), seasonOf('4', [])],
    );
    expect(merged.map((p) => [p.ref, p.inSquad])).toEqual([
      ['1', true],
      ['3', false], // left mid-season, still counts in the totals
      // '4' has no numbers at all: not stored
    ]);
    expect(merged[1].shirtNumber).toBeNull();
  });
});
