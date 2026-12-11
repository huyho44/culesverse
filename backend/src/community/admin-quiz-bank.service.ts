import { Injectable } from '@nestjs/common';
import { Prisma } from '@prisma/client';
import { assertNotEmpty } from '../common/admin/admin-helpers.js';
import { afterCreatedAt, createdAtCursor } from '../common/admin/admin-list.js';
import { toDateOnly } from '../common/dates.js';
import { AppException } from '../common/errors/app.exception.js';
import { toPage } from '../common/pagination/pagination.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { validateQuestionOptions } from './daily-quiz-rules.js';
import {
  AdminQuizQuestionListQueryDto,
  CreateQuizQuestionDto,
  QuizBankOptionInputDto,
  UpdateQuizQuestionDto,
} from './dto/admin-quiz-bank.dto.js';

/** The admin view includes the correct answers (never sent by the public API). */
const BANK_SELECT = {
  id: true,
  prompt: true,
  explanation: true,
  topic: true,
  difficulty: true,
  isActive: true,
  lastUsedOn: true,
  createdAt: true,
  options: {
    orderBy: { sortOrder: 'asc' },
    select: { id: true, label: true, isCorrect: true },
  },
} satisfies Prisma.QuizBankQuestionSelect;

type BankRow = Prisma.QuizBankQuestionGetPayload<{
  select: typeof BANK_SELECT;
}>;

const toView = (q: BankRow) => ({ ...q, lastUsedOn: toDateOnly(q.lastUsedOn) });

const optionsInput = (options: QuizBankOptionInputDto[]) =>
  options.map((o, i) => ({
    label: o.label,
    isCorrect: o.isCorrect,
    sortOrder: i + 1,
  }));

/**
 * FR-27 with change log A-13: the question bank of the daily quiz. Administrators only
 * (RolesGuard). Questions are never deleted: isActive: false takes one out of the pick.
 */
@Injectable()
export class AdminQuizBankService {
  constructor(private readonly prisma: PrismaService) {}

  /** GET /admin/quiz-questions: newest first. */
  async list(query: AdminQuizQuestionListQueryDto) {
    const rows = await this.prisma.quizBankQuestion.findMany({
      where: {
        AND: [
          { difficulty: query.difficulty, isActive: query.active },
          afterCreatedAt(query.cursor),
        ],
      },
      orderBy: [{ createdAt: 'desc' }, { id: 'desc' }],
      take: query.limit + 1,
      select: BANK_SELECT,
    });
    const page = toPage(rows, query.limit, createdAtCursor);
    return { items: page.items.map(toView), nextCursor: page.nextCursor };
  }

  async create(adminId: string, dto: CreateQuizQuestionDto) {
    assertOneCorrect(dto.options);
    const { options, ...fields } = dto;
    const question = await this.prisma.quizBankQuestion.create({
      data: {
        ...fields,
        createdById: adminId,
        options: { create: optionsInput(options) },
      },
      select: BANK_SELECT,
    });
    return toView(question);
  }

  async update(id: string, dto: UpdateQuizQuestionDto) {
    assertNotEmpty(dto);
    if (dto.options) assertOneCorrect(dto.options);
    const { options, ...fields } = dto;

    return this.prisma.$transaction(async (tx) => {
      if ((await tx.quizBankQuestion.count({ where: { id } })) === 0) {
        throw AppException.notFound('Quiz question');
      }
      if (options) {
        // Safe at any time: quizzes already made keep their own copy of the options.
        await tx.quizBankOption.deleteMany({ where: { questionId: id } });
        await tx.quizBankOption.createMany({
          data: optionsInput(options).map((o) => ({ ...o, questionId: id })),
        });
      }
      const updated = await tx.quizBankQuestion.update({
        where: { id },
        // prompt or difficulty sent as null never get here: the DTO rejects them (400).
        data: fields,
        select: BANK_SELECT,
      });
      return toView(updated);
    });
  }
}

function assertOneCorrect(options: { isCorrect: boolean }[]) {
  const errors = validateQuestionOptions(options);
  if (errors.length > 0) {
    throw AppException.badRequest(
      'A quiz question needs exactly one correct answer.',
      errors,
    );
  }
}
