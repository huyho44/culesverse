import { ApiPropertyOptional } from '@nestjs/swagger';
import { UserRole, UserStatus } from '@prisma/client';
import { Transform } from 'class-transformer';
import {
  IsEnum,
  IsOptional,
  IsString,
  MaxLength,
  ValidateIf,
} from 'class-validator';
import { PaginationQueryDto } from '../../common/pagination/pagination.js';

/** GET /admin/users?q=&role=&status= */
export class AdminUserListQueryDto extends PaginationQueryDto {
  /** Part of the display name or e-mail address, any case. */
  @ApiPropertyOptional({ maxLength: 100 })
  @IsOptional()
  @Transform(({ value }: { value: unknown }) =>
    typeof value === 'string' ? value.trim() : value,
  )
  @IsString()
  @MaxLength(100)
  q?: string;

  @ApiPropertyOptional({ enum: UserRole })
  @IsOptional()
  @IsEnum(UserRole)
  role?: UserRole;

  @ApiPropertyOptional({ enum: UserStatus })
  @IsOptional()
  @IsEnum(UserStatus)
  status?: UserStatus;
}

/**
 * PATCH /admin/users/:id. Both fields may be left out, but neither can be null (ValidateIf instead
 * of IsOptional, which would let null through to a NOT NULL column).
 */
export class UpdateUserDto {
  @ApiPropertyOptional({ enum: UserRole })
  @ValidateIf((_, v) => v !== undefined)
  @IsEnum(UserRole)
  role?: UserRole;

  /** SUSPENDED signs the user out everywhere and refuses every request until ACTIVE again. */
  @ApiPropertyOptional({ enum: UserStatus })
  @ValidateIf((_, v) => v !== undefined)
  @IsEnum(UserStatus)
  status?: UserStatus;
}
