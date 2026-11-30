import { Global, Module } from '@nestjs/common';
import { PrismaService } from './prisma.service.js';

@Global() // mọi module khác dùng được PrismaService mà không phải import lại
@Module({ providers: [PrismaService], exports: [PrismaService] })
export class PrismaModule { }
