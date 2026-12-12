import { Injectable } from '@nestjs/common';
import { AppException } from '../common/errors/app.exception.js';
import { assertPhoto, UploadedPhoto } from '../common/uploads/photo.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { photoPath } from './venue-photo.js';

/**
 * Uploaded venue photos (FR-26, change log D-07 / A-15). One photo per venue, stored in
 * PostgreSQL: the API container has no permanent disk, and a few small photos do not justify
 * a separate storage service.
 */
@Injectable()
export class VenuePhotoService {
  constructor(private readonly prisma: PrismaService) {}

  /** Adds or replaces the photo. The picture and `image_url` change together or not at all. */
  async save(venueId: string, file: UploadedPhoto | undefined) {
    const photo = assertPhoto(file);
    await this.ensureVenue(venueId);
    const createdAt = new Date();
    const imageUrl = photoPath(venueId, createdAt);
    const row = { ...photo, createdAt };
    await this.prisma.$transaction([
      this.prisma.venuePhoto.upsert({
        where: { venueId },
        create: { venueId, ...row },
        update: row,
      }),
      this.prisma.venue.update({ where: { id: venueId }, data: { imageUrl } }),
    ]);
    return { imageUrl };
  }

  /** Back to the club stripes. Removing a photo that is not there is fine (idempotent DELETE). */
  async remove(venueId: string): Promise<void> {
    await this.ensureVenue(venueId);
    await this.prisma.$transaction([
      this.prisma.venuePhoto.deleteMany({ where: { venueId } }),
      this.prisma.venue.update({
        where: { id: venueId },
        data: { imageUrl: null },
      }),
    ]);
  }

  async get(venueId: string) {
    const photo = await this.prisma.venuePhoto.findUnique({
      where: { venueId },
    });
    if (!photo) throw AppException.notFound('Photo');
    return photo;
  }

  private async ensureVenue(id: string) {
    if ((await this.prisma.venue.count({ where: { id } })) === 0) {
      throw AppException.notFound('Venue');
    }
  }
}
