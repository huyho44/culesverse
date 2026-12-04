import { PlayerPosition, TransferDirection } from '@prisma/client';
import {
  cleanTransferType,
  parseMeasure,
  parseRating,
  pickHeadCoach,
  RawCoach,
  RawPlayerStats,
  RawTransferEntry,
  toClubProfile,
  toPlayerSeason,
  toSquad,
  toTransfers,
} from './api-football.club-mapper.js';

const BARCA = 529;
const team = (id: number, name: string) => ({
  id,
  name,
  logo: `https://media.api-sports.io/football/teams/${id}.png`,
});

describe('API-Football club mapper', () => {
  it('maps the team and its stadium (GET /teams)', () => {
    const profile = toClubProfile({
      team: {
        id: BARCA,
        name: 'Barcelona',
        founded: 1899,
        logo: 'https://media.api-sports.io/football/teams/529.png',
      },
      venue: {
        name: 'Camp Nou',
        city: 'Barcelona',
        capacity: 55926,
        image: 'https://media.api-sports.io/football/venues/19939.png',
      },
    });
    expect(profile).toEqual({
      name: 'Barcelona',
      foundedYear: 1899,
      logoUrl: 'https://media.api-sports.io/football/teams/529.png',
      stadium: {
        name: 'Camp Nou',
        city: 'Barcelona',
        capacity: 55926,
        imageUrl: 'https://media.api-sports.io/football/venues/19939.png',
      },
    });
  });

  it('picks the coach whose open spell at the club started last (GET /coachs)', () => {
    const coach = (
      name: string,
      start: string,
      end: string | null,
    ): RawCoach => ({
      name,
      nationality: 'Germany',
      photo: null,
      birth: { date: '1965-02-24' },
      career: [{ team: { id: BARCA }, start, end }],
    });
    const head = pickHeadCoach(
      [
        coach('Xavi', '2021-11-06', '2024-06-30'), // left
        coach('R. Sanchez', '2023-07-01', null), // open, but older
        coach('H. Flick', '2024-05-01', null),
      ],
      BARCA,
    );
    expect(head?.name).toBe('H. Flick');
    expect(head?.since).toEqual(new Date('2024-05-01T00:00:00Z'));
    expect(head?.birthDate).toEqual(new Date('1965-02-24T00:00:00Z'));
    expect(
      pickHeadCoach([coach('Xavi', '2021-11-06', '2024-06-30')], BARCA),
    ).toBeNull();
  });

  it('maps the squad list and its positions (GET /players/squads)', () => {
    const squad = toSquad({
      players: [
        {
          id: 182718,
          name: 'Joan García',
          number: 1,
          position: 'Goalkeeper',
          photo: 'p.png',
        },
        {
          id: 386828,
          name: 'Lamine Yamal',
          number: 10,
          position: 'Attacker',
          photo: null,
        },
        {
          id: 1,
          name: 'Unknown',
          number: null,
          position: 'Coach',
          photo: null,
        },
      ],
    });
    expect(squad.map((p) => p.position)).toEqual([
      PlayerPosition.GOALKEEPER,
      PlayerPosition.ATTACKER,
      null,
    ]);
    expect(squad[1]).toEqual({
      ref: '386828',
      name: 'Lamine Yamal',
      shirtNumber: 10,
      position: PlayerPosition.ATTACKER,
      photoUrl: null,
    });
    expect(toSquad(undefined)).toEqual([]);
  });

  it('reads heights, weights and ratings the way the provider writes them', () => {
    expect(parseMeasure('190')).toBe(190);
    expect(parseMeasure('189 cm')).toBe(189);
    expect(parseMeasure(null)).toBeNull();
    expect(parseRating('7.08')).toBe(7.08);
    expect(parseRating('9.850000')).toBe(9.85);
    expect(parseRating('0')).toBeNull(); // no rated match
    expect(parseRating('0.84')).toBeNull(); // not a real rating
    expect(parseRating(null)).toBeNull();
  });

  it('keeps only the numbers for our club and leaves missing values null (GET /players)', () => {
    const stats = (teamId: number, leagueId: number, goals: number | null) => ({
      team: { id: teamId },
      league: {
        id: leagueId,
        name: `League ${leagueId}`,
        logo: null,
        season: 2026,
      },
      games: {
        appearences: 12,
        lineups: 10,
        minutes: 900,
        position: 'Midfielder',
        rating: '7.62',
      },
      goals: { total: goals, assists: null },
      cards: { yellow: 2, red: 0 },
    });
    const raw: RawPlayerStats = {
      player: {
        id: 44,
        name: 'Rodri',
        firstname: 'Rodrigo',
        lastname: 'Hernández Cascante',
        birth: { date: '1996-06-22', place: 'Madrid' },
        nationality: 'Spain',
        height: '190',
        weight: '82',
        injured: false,
        photo: 'https://media.api-sports.io/football/players/44.png',
      },
      statistics: [
        stats(BARCA, 140, 1),
        stats(50, 39, 3),
        stats(BARCA, 2, null),
      ],
    };
    const season = toPlayerSeason(raw, BARCA);

    expect(season.player).toMatchObject({
      ref: '44',
      fullName: 'Rodrigo Hernández Cascante',
      birthDate: new Date('1996-06-22T00:00:00Z'),
      heightCm: 190,
      position: PlayerPosition.MIDFIELDER,
    });
    expect(season.stats.map((s) => s.competitionRef)).toEqual([
      '140:2026',
      '2:2026',
    ]);
    expect(season.stats[0]).toMatchObject({
      appearances: 12,
      starts: 10,
      goals: 1,
      rating: 7.62,
    });
    expect(season.stats[1].goals).toBeNull(); // not supplied -> null, never 0 (FR-06)
    expect(season.stats[1].assists).toBeNull();
  });

  it('cleans transfer types', () => {
    expect(cleanTransferType('€ 20M')).toBe('€ 20M');
    expect(cleanTransferType('6M €')).toBe('€ 6M');
    expect(cleanTransferType('€ Free')).toBe('Free');
    expect(cleanTransferType('Loan')).toBe('Loan');
    for (const unknown of ['N/A', '-', '€ N/A', null, ' '])
      expect(cleanTransferType(unknown)).toBeNull();
  });

  it('keeps one row when the provider repeats a move a few days apart', () => {
    const loan = (date: string, type: string | null) => ({
      date,
      type,
      teams: { in: team(BARCA, 'Barcelona'), out: team(42, 'Arsenal') },
    });
    const moves = toTransfers(
      [
        {
          player: { id: 643, name: 'Gabriel Jesus' },
          transfers: [
            loan('2026-08-31', 'Transfer'), // repeat, 1 day later
            loan('2026-08-30', null),
            loan('2026-12-01', 'Loan'), // months later: a new move
          ],
        },
      ],
      BARCA,
    );
    expect(moves.map((m) => [m.key, m.type])).toEqual([
      ['643|2026-08-30|42|529', 'Transfer'], // the earliest copy, with the known type
      ['643|2026-12-01|42|529', 'Loan'],
    ]);
  });

  it('turns moves into IN / OUT rows seen from our club (GET /transfers)', () => {
    const raw: RawTransferEntry[] = [
      {
        player: { id: 643, name: 'Gabriel Jesus' },
        transfers: [
          {
            date: '2026-08-31',
            type: 'Transfer',
            teams: { in: team(BARCA, 'Barcelona'), out: team(42, 'Arsenal') },
          },
          {
            date: '2017-01-01',
            type: '€ 32M',
            teams: {
              in: team(42, 'Arsenal'),
              out: team(50, 'Manchester City'),
            },
          },
        ],
      },
      {
        player: { id: 900, name: 'Toni Fernández' },
        transfers: [
          {
            date: '2026-08-31',
            type: 'Loan',
            teams: { in: team(517, 'Venezia'), out: team(BARCA, 'Barcelona') },
          },
          {
            date: '2026-08-31',
            type: 'Loan',
            teams: { in: team(517, 'Venezia'), out: team(BARCA, 'Barcelona') },
          }, // repeated
          {
            date: '2025-07-01',
            type: 'N/A',
            teams: {
              in: team(BARCA, 'Barcelona'),
              out: team(BARCA, 'Barcelona'),
            },
          }, // to itself
          {
            date: null,
            type: 'Loan',
            teams: { in: team(BARCA, 'Barcelona'), out: team(517, 'Venezia') },
          }, // no date
        ],
      },
    ];
    raw.push({
      player: { id: 855, name: 'João Cancelo' },
      transfers: [
        {
          date: '2026-01-12',
          type: 'Loan',
          teams: {
            in: team(BARCA, 'Barcelona'),
            out: { id: null, name: 'Al Hilal', logo: null },
          },
        },
        {
          date: '2017-07-01',
          type: 'N/A',
          teams: {
            in: { id: null, name: null, logo: null },
            out: team(BARCA, 'Barcelona'),
          },
        },
      ],
    });
    const moves = toTransfers(raw, BARCA);
    const byKey = (key: string) => moves.find((m) => m.key === key);

    // Oldest first; the repeated Venezia loan, the move to itself and the undated one are gone.
    expect(moves.map((m) => m.key)).toEqual([
      '855|2017-07-01|529|?',
      '855|2026-01-12|Al Hilal|529',
      '643|2026-08-31|42|529', // same day: provider order kept
      '900|2026-08-31|529|517',
    ]);
    expect(byKey('643|2026-08-31|42|529')).toEqual({
      key: '643|2026-08-31|42|529',
      playerRef: '643',
      playerName: 'Gabriel Jesus',
      playerPhotoUrl: 'https://media.api-sports.io/football/players/643.png',
      date: new Date('2026-08-31T00:00:00Z'),
      type: 'Transfer',
      direction: TransferDirection.IN,
      otherTeam: {
        ref: '42',
        name: 'Arsenal',
        crestUrl: 'https://media.api-sports.io/football/teams/42.png',
      },
    });
    expect(byKey('900|2026-08-31|529|517')).toMatchObject({
      direction: TransferDirection.OUT,
      otherTeam: { name: 'Venezia' },
      type: 'Loan',
    });
    // The provider does not always know the other club: what it gives is kept, the rest is null.
    expect(byKey('855|2026-01-12|Al Hilal|529')).toMatchObject({
      direction: TransferDirection.IN,
      otherTeam: { ref: null, name: 'Al Hilal', crestUrl: null },
    });
    expect(byKey('855|2017-07-01|529|?')).toMatchObject({
      direction: TransferDirection.OUT,
      type: null,
      otherTeam: { ref: null, name: null, crestUrl: null },
    });
  });
});
