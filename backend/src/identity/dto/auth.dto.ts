import { ApiProperty } from '@nestjs/swagger';
import { Transform } from 'class-transformer';
import { IsEmail, IsNotEmpty, IsString, Length, MaxLength } from 'class-validator';

const trim = ({ value }: { value: unknown }) => (typeof value === 'string' ? value.trim() : value);
const normalizeEmail = ({ value }: { value: unknown }) =>
  typeof value === 'string' ? value.trim().toLowerCase() : value;

/** POST /auth/register */
export class RegisterDto {
  @ApiProperty({ example: 'cule@example.com' })
  @Transform(normalizeEmail)
  @IsEmail()
  @MaxLength(254)
  email!: string;

  @ApiProperty({ example: 'Visca1899!', minLength: 8, maxLength: 64 })
  @IsString()
  @Length(8, 64)
  password!: string;

  @ApiProperty({ example: 'CuleHCM', minLength: 2, maxLength: 50 })
  @Transform(trim)
  @IsString()
  @Length(2, 50)
  displayName!: string;
}

/** POST /auth/login – contract C-01 */
export class LoginDto {
  @ApiProperty({ example: 'cule@example.com' })
  @Transform(normalizeEmail)
  @IsEmail()
  @MaxLength(254)
  email!: string;

  @ApiProperty({ example: 'Visca1899!' })
  @IsString()
  @Length(8, 64)
  password!: string;
}

/** POST /auth/refresh and POST /auth/logout */
export class RefreshTokenDto {
  @ApiProperty({ description: 'The refreshToken returned by login or the previous refresh' })
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  refreshToken!: string;
}
