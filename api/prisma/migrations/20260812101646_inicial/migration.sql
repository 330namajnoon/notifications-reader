-- CreateTable
CREATE TABLE `notifications` (
    `id` VARCHAR(191) NOT NULL,
    `userSub` VARCHAR(191) NOT NULL,
    `deviceId` VARCHAR(191) NOT NULL,
    `packageName` VARCHAR(191) NOT NULL,
    `appLabel` VARCHAR(191) NULL,
    `notifKey` VARCHAR(191) NOT NULL,
    `title` TEXT NULL,
    `text` TEXT NULL,
    `subText` TEXT NULL,
    `category` VARCHAR(64) NULL,
    `postedAt` DATETIME(3) NOT NULL,
    `receivedAt` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),

    INDEX `notifications_userSub_postedAt_idx`(`userSub`, `postedAt`),
    INDEX `notifications_userSub_packageName_idx`(`userSub`, `packageName`),
    UNIQUE INDEX `notifications_userSub_notifKey_postedAt_key`(`userSub`, `notifKey`, `postedAt`),
    PRIMARY KEY (`id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
