/*
 * Copyright 2026 host4ideas (https://github.com/host4ideas)
 * Copyright 2026 LocalWarmEdge contributors
 * SPDX-License-Identifier: AGPL-3.0-only
 *
 * This file is part of LocalWarmEdge by host4ideas.
 * Project: https://github.com/host4ideas/LocalWarmEdge
 *
 * Additional attribution terms under GNU AGPL v3 section 7(b): see NOTICE.
 *
 * LocalWarmEdge is free software: you can redistribute it and/or modify it
 * under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, version 3 of the License.
 *
 * LocalWarmEdge is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY
 * or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Affero General Public
 * License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with LocalWarmEdge. If not, see <https://www.gnu.org/licenses/>.
 */
package io.github.host4ideas.localwarmedge.core

/**
 * A LiteRT-LM bundle that can be fetched in one tap. Entries mirror the `.litertlm` rows in
 * Google AI Edge Gallery's public model allowlist, pinned to a commit so a download cannot change
 * underneath the user. No model binary ships in the APK.
 */
data class CatalogModel(
    val id: String,
    val name: String,
    val description: String,
    val repoId: String,
    val fileName: String,
    val revision: String,
    val sizeBytes: Long,
    val minRamGb: Int,
    val license: String,
    val requiresToken: Boolean = false,
    val requiresApproval: Boolean = false,
) {
    val downloadUrl: String
        get() = "https://huggingface.co/$repoId/resolve/$revision/$fileName"

    val sizeLabel: String
        get() = ModelStorage.formatBytes(sizeBytes)

    val ramLabel: String
        get() = "$minRamGb GB+ RAM"

    val accessLabel: String?
        get() = when {
            requiresApproval -> "HF approval"
            requiresToken -> "HF token"
            else -> null
        }
}

object ModelCatalog {
    val models: List<CatalogModel> = listOf(
        CatalogModel(
            id = "qwen2.5-1.5b-instruct",
            name = "Qwen2.5 1.5B Instruct",
            description = "Strong multilingual chat and writing. Apache-2.0, no Hugging Face " +
                "account needed.",
            repoId = "litert-community/Qwen2.5-1.5B-Instruct",
            fileName = "Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv4096.litertlm",
            revision = "5e6e7a58d03777898b31330a15d2e0a5a9107de3",
            sizeBytes = 1_597_922_856L,
            minRamGb = 6,
            license = "Apache-2.0",
        ),
        CatalogModel(
            id = "deepseek-r1-distill-qwen-1.5b",
            name = "DeepSeek-R1 Distill 1.5B",
            description = "Reasoning-tuned Qwen 1.5B. MIT licensed and downloadable without a " +
                "token.",
            repoId = "litert-community/DeepSeek-R1-Distill-Qwen-1.5B",
            fileName = "DeepSeek-R1-Distill-Qwen-1.5B_multi-prefill-seq_q8_ekv4096.litertlm",
            revision = "e34bb88632342d1f9640bad579a45134eb1cf988",
            sizeBytes = 1_833_451_520L,
            minRamGb = 6,
            license = "MIT",
        ),
        CatalogModel(
            id = "mobile-actions-270m",
            name = "MobileActions 270M",
            description = "Function-calling model for safe device actions. Pair it with a chat " +
                "model through Model handoffs. Needs a free Hugging Face token.",
            repoId = "litert-community/functiongemma-270m-ft-mobile-actions",
            fileName = "mobile_actions_q8_ekv1024.litertlm",
            revision = "38942192c9b723af836d489074823ff33d4a3e7a",
            sizeBytes = 288_964_608L,
            minRamGb = 6,
            license = "Gemma Terms",
            requiresToken = true,
        ),
        CatalogModel(
            id = "gemma-4-e2b",
            name = "Gemma 4 E2B",
            description = "Google's newest small Gemma. Strong reasoning and writing on 8 GB+ " +
                "devices. Apache-2.0, no token.",
            repoId = "litert-community/gemma-4-E2B-it-litert-lm",
            fileName = "gemma-4-E2B-it.litertlm",
            revision = "6e5c4f1e395deb959c494953478fa5cec4b8008f",
            sizeBytes = 2_588_147_712L,
            minRamGb = 8,
            license = "Apache-2.0",
        ),
        CatalogModel(
            id = "gemma3-1b-it",
            name = "Gemma 3 1B IT",
            description = "Lightweight Google model, quick on CPU. Needs a free Hugging Face " +
                "token and accepting the Gemma license.",
            repoId = "litert-community/Gemma3-1B-IT",
            fileName = "gemma3-1b-it-int4.litertlm",
            revision = "42d538a932e8d5b12e6b3b455f5572560bd60b2c",
            sizeBytes = 584_417_280L,
            minRamGb = 6,
            license = "Gemma Terms",
            requiresToken = true,
        ),
        CatalogModel(
            id = "gemma-3n-e2b",
            name = "Gemma 3n E2B",
            description = "Google multimodal preview used for text chat here. Manual Hugging " +
                "Face approval is required.",
            repoId = "google/gemma-3n-E2B-it-litert-lm",
            fileName = "gemma-3n-E2B-it-int4.litertlm",
            revision = "ba9ca88da013b537b6ed38108be609b8db1c3a16",
            sizeBytes = 3_655_827_456L,
            minRamGb = 8,
            license = "Gemma Terms",
            requiresToken = true,
            requiresApproval = true,
        ),
        CatalogModel(
            id = "gemma-4-e4b",
            name = "Gemma 4 E4B",
            description = "Larger Gemma 4 for better answers when the device has 12 GB+ RAM. " +
                "Apache-2.0, no token.",
            repoId = "litert-community/gemma-4-E4B-it-litert-lm",
            fileName = "gemma-4-E4B-it.litertlm",
            revision = "28299f30ee4d43294517a4ac93abd6163412f07f",
            sizeBytes = 3_659_530_240L,
            minRamGb = 12,
            license = "Apache-2.0",
        ),
        CatalogModel(
            id = "ccore-web-coder-4b",
            name = "CCORE Web Coder 4B",
            description = "Turns a brief into a single-file React website, slide deck or " +
                "infographic. 4B, 16K context, Apache-2.0, no token. Best on 12 GB+ flagships.",
            repoId = "litert-community/CCORE-Web-Coder-4B",
            fileName = "CCORE-Web-Coder-4B_int8_kv16384.litertlm",
            revision = "db11c07a5b4ecdaa28bafc3b1f9cf1f5af1efba4",
            sizeBytes = 4_354_719_744L,
            minRamGb = 12,
            license = "Apache-2.0",
        ),
        CatalogModel(
            id = "gemma-3n-e4b",
            name = "Gemma 3n E4B",
            description = "The largest catalog option. Multimodal preview with text chat " +
                "support here; manual Hugging Face approval.",
            repoId = "google/gemma-3n-E4B-it-litert-lm",
            fileName = "gemma-3n-E4B-it-int4.litertlm",
            revision = "297ed75955702dec3503e00c2c2ecbbf475300bc",
            sizeBytes = 4_919_541_760L,
            minRamGb = 12,
            license = "Gemma Terms",
            requiresToken = true,
            requiresApproval = true,
        ),
    )

    fun byId(id: String): CatalogModel? = models.firstOrNull { it.id == id }
}
