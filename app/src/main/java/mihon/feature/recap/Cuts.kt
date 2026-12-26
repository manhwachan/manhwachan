package mihon.feature.recap

import eu.kanade.tachiyomi.R

/** The paper cut-outs there are of each letter and digit. */
internal val CUTS: Map<Char, List<Cut>> = mapOf(
    '0' to listOf(
        Cut(R.drawable.cut_0, 1f, 0.763f, 4f, 0.03f),
    ),
    '1' to listOf(
        Cut(R.drawable.cut_1, 1f, 0.621f, -3f, -0.02f),
    ),
    '2' to listOf(
        Cut(R.drawable.cut_2, 1f, 0.797f, 4f, 0.03f),
    ),
    '3' to listOf(
        Cut(R.drawable.cut_3, 1f, 0.767f, -3f, -0.02f),
    ),
    '4' to listOf(
        Cut(R.drawable.cut_4, 1f, 0.672f, 4f, 0.03f),
    ),
    '5' to listOf(
        Cut(R.drawable.cut_5, 1f, 0.73f, -3f, -0.02f),
    ),
    '6' to listOf(
        Cut(R.drawable.cut_6, 1f, 0.736f, 4f, 0.03f),
    ),
    '7' to listOf(
        Cut(R.drawable.cut_7, 1f, 0.755f, -3f, -0.02f),
    ),
    '8' to listOf(
        Cut(R.drawable.cut_8, 1f, 0.694f, 4f, 0.03f),
    ),
    '9' to listOf(
        Cut(R.drawable.cut_9, 1f, 0.76f, -3f, -0.02f),
    ),
    'A' to listOf(
        Cut(R.drawable.cut_a1, 0.984f, 0.655f, -3f, 0.024f),
        Cut(R.drawable.cut_x_a_1, 0.647f, 0.91f, -4.7f, -0.021f),
        Cut(R.drawable.cut_x_a_2, 0.698f, 0.953f, -3.9f, 0.02f),
        Cut(R.drawable.cut_x_a_3, 0.684f, 0.905f, -2f, 0.034f),
        Cut(R.drawable.cut_x_a_4, 0.67f, 0.878f, -4.4f, 0.016f),
    ),
    'B' to listOf(
        Cut(R.drawable.cut_x_b_1, 0.647f, 0.928f, -2.2f, -0.012f),
        Cut(R.drawable.cut_x_b_2, 0.698f, 0.793f, -5f, 0.025f),
    ),
    'C' to listOf(
        Cut(R.drawable.cut_x_c_1, 0.707f, 0.974f, 3.2f, 0.032f),
        Cut(R.drawable.cut_x_c_2, 0.64f, 0.865f, 3.3f, 0.003f),
    ),
    'D' to listOf(
        Cut(R.drawable.cut_d1, 0.979f, 0.86f, 4f, -0.01f),
        Cut(R.drawable.cut_x_d_1, 0.684f, 1.024f, -2.3f, -0.008f),
        Cut(R.drawable.cut_x_d_2, 0.64f, 0.985f, -2.1f, 0.014f),
    ),
    'E' to listOf(
        Cut(R.drawable.cut_e1, 0.986f, 0.934f, 3f, -0.014f),
        Cut(R.drawable.cut_e2, 1f, 0.528f, 2f, -0.023f),
        Cut(R.drawable.cut_e3, 0.988f, 0.774f, -4f, -0.014f),
        Cut(R.drawable.cut_x_e_1, 0.653f, 0.843f, 4.6f, -0.024f),
        Cut(R.drawable.cut_x_e_2, 0.691f, 0.976f, 3.3f, 0.025f),
        Cut(R.drawable.cut_x_e_3, 0.681f, 0.802f, 5.3f, 0.031f),
        Cut(R.drawable.cut_x_e_4, 0.707f, 0.799f, 2.1f, 0.008f),
    ),
    'F' to listOf(
        Cut(R.drawable.cut_x_f_1, 0.707f, 0.793f, -3.7f, -0.012f),
        Cut(R.drawable.cut_x_f_2, 0.684f, 0.752f, -3.4f, 0.021f),
    ),
    'G' to listOf(
        Cut(R.drawable.cut_g1, 1.007f, 0.776f, -4f, 0.014f),
        Cut(R.drawable.cut_x_g_1, 0.709f, 0.902f, 4.3f, 0.002f),
        Cut(R.drawable.cut_x_g_2, 0.66f, 0.81f, 3.6f, 0.026f),
    ),
    'H' to listOf(
        Cut(R.drawable.cut_h1, 0.895f, 0.971f, 3f, -0.005f),
        Cut(R.drawable.cut_x_h_1, 0.665f, 0.881f, 2.7f, -0.007f),
        Cut(R.drawable.cut_x_h_2, 0.647f, 0.993f, 2.5f, -0.03f),
        Cut(R.drawable.cut_x_h_3, 0.677f, 0.718f, -3.9f, -0.016f),
        Cut(R.drawable.cut_x_h_4, 0.716f, 0.802f, -2.7f, -0.034f),
    ),
    'I' to listOf(
        Cut(R.drawable.cut_i1, 1f, 0.595f, -5f, 0.014f),
        Cut(R.drawable.cut_x_i_1, 0.695f, 0.983f, -3.8f, 0.027f),
        Cut(R.drawable.cut_x_i_2, 0.642f, 0.62f, -2.7f, 0.028f),
        Cut(R.drawable.cut_x_i_3, 0.684f, 0.524f, 1.6f, 0.017f),
        Cut(R.drawable.cut_x_i_4, 0.635f, 0.645f, 4.9f, -0.029f),
    ),
    'J' to listOf(
        Cut(R.drawable.cut_x_j_1, 0.667f, 0.826f, 4.4f, 0.003f),
        Cut(R.drawable.cut_x_j_2, 0.74f, 0.635f, 3.8f, 0.006f),
    ),
    'K' to listOf(
        Cut(R.drawable.cut_x_k_1, 0.667f, 0.909f, -2.5f, 0.006f),
        Cut(R.drawable.cut_x_k_2, 0.656f, 0.908f, -3.2f, 0.003f),
    ),
    'L' to listOf(
        Cut(R.drawable.cut_x_l_1, 0.66f, 0.93f, -3.6f, -0.019f),
        Cut(R.drawable.cut_x_l_2, 0.688f, 0.676f, -2.7f, 0.025f),
        Cut(R.drawable.cut_x_l_3, 0.702f, 0.775f, -4f, 0.011f),
        Cut(R.drawable.cut_x_l_4, 0.658f, 0.873f, -4.1f, -0.018f),
    ),
    'M' to listOf(
        Cut(R.drawable.cut_x_m_1, 0.726f, 1.061f, 2.2f, -0.033f),
        Cut(R.drawable.cut_x_m_2, 0.653f, 1.174f, 4f, -0.011f),
    ),
    'N' to listOf(
        Cut(R.drawable.cut_x_n_1, 0.721f, 1f, 2.9f, -0.027f),
        Cut(R.drawable.cut_x_n_2, 0.679f, 1.003f, 3.5f, 0.021f),
        Cut(R.drawable.cut_x_n_3, 0.679f, 0.692f, 2f, 0.011f),
        Cut(R.drawable.cut_x_n_4, 0.705f, 0.904f, 4.9f, 0.007f),
    ),
    'O' to listOf(
        Cut(R.drawable.cut_o1, 0.995f, 0.843f, 4f, -0.019f),
        Cut(R.drawable.cut_x_o_1, 0.679f, 0.894f, -2.9f, -0.007f),
        Cut(R.drawable.cut_x_o_2, 0.651f, 0.886f, -4.6f, -0.021f),
        Cut(R.drawable.cut_x_o_3, 0.733f, 0.844f, -2.2f, -0.029f),
        Cut(R.drawable.cut_x_o_4, 0.742f, 0.824f, -5.2f, -0.025f),
    ),
    'P' to listOf(
        Cut(R.drawable.cut_x_p_1, 0.688f, 0.767f, 1.9f, 0.023f),
        Cut(R.drawable.cut_x_p_2, 0.742f, 0.959f, 4.2f, -0.023f),
    ),
    'Q' to listOf(
        Cut(R.drawable.cut_x_q_1, 0.705f, 0.891f, -3.1f, 0.021f),
        Cut(R.drawable.cut_x_q_2, 0.626f, 0.903f, -2.7f, -0.018f),
    ),
    'R' to listOf(
        Cut(R.drawable.cut_r1, 0.974f, 0.792f, -4f, 0.01f),
        Cut(R.drawable.cut_r2, 0.984f, 0.771f, 5f, 0.019f),
        Cut(R.drawable.cut_x_r_1, 0.635f, 0.919f, 4.9f, -0.034f),
        Cut(R.drawable.cut_x_r_2, 0.688f, 0.993f, 4.5f, -0.032f),
        Cut(R.drawable.cut_x_r_3, 0.695f, 0.98f, 5f, 0.011f),
        Cut(R.drawable.cut_x_r_4, 0.679f, 0.955f, 1.6f, 0.003f),
    ),
    'S' to listOf(
        Cut(R.drawable.cut_x_s_1, 0.665f, 0.794f, -2f, 0.025f),
        Cut(R.drawable.cut_x_s_2, 0.67f, 0.667f, -4.4f, 0.028f),
        Cut(R.drawable.cut_x_s_3, 0.679f, 0.935f, -3.3f, -0.031f),
        Cut(R.drawable.cut_x_s_4, 0.658f, 0.82f, -2.4f, 0.022f),
    ),
    'T' to listOf(
        Cut(R.drawable.cut_t1, 1.005f, 0.801f, 3f, -0.019f),
        Cut(R.drawable.cut_t2, 0.986f, 0.79f, -3f, 0.014f),
        Cut(R.drawable.cut_t3, 1f, 0.714f, -3f, 0.019f),
        Cut(R.drawable.cut_x_t_1, 0.626f, 0.662f, 3.3f, -0.001f),
        Cut(R.drawable.cut_x_t_2, 0.672f, 0.9f, 2.3f, -0.027f),
        Cut(R.drawable.cut_x_t_3, 0.723f, 0.74f, 5.4f, 0.011f),
        Cut(R.drawable.cut_x_t_4, 0.702f, 0.983f, 2.7f, -0.007f),
    ),
    'U' to listOf(
        Cut(R.drawable.cut_x_u_1, 0.667f, 0.882f, -3.7f, -0.012f),
        Cut(R.drawable.cut_x_u_2, 0.716f, 0.857f, -3.4f, 0.004f),
        Cut(R.drawable.cut_x_u_3, 0.693f, 0.879f, -3.2f, -0.004f),
        Cut(R.drawable.cut_x_u_4, 0.63f, 0.708f, -3.4f, 0.012f),
    ),
    'V' to listOf(
        Cut(R.drawable.cut_x_v_1, 0.626f, 0.87f, -4.2f, -0.03f),
        Cut(R.drawable.cut_x_v_2, 0.693f, 0.899f, -4.1f, -0.006f),
    ),
    'W' to listOf(
        Cut(R.drawable.cut_x_w_1, 0.719f, 1.129f, 2f, 0.005f),
        Cut(R.drawable.cut_x_w_2, 0.672f, 1.138f, 4.5f, 0.033f),
    ),
    'X' to listOf(
        Cut(R.drawable.cut_x_x_1, 0.637f, 1.055f, -5.3f, -0.027f),
        Cut(R.drawable.cut_x_x_2, 0.667f, 0.916f, -1.6f, -0.006f),
    ),
    'Y' to listOf(
        Cut(R.drawable.cut_x_y_1, 0.677f, 0.818f, 2.4f, 0.003f),
        Cut(R.drawable.cut_x_y_2, 0.653f, 0.886f, 5.3f, 0.005f),
        Cut(R.drawable.cut_x_y_3, 0.686f, 0.925f, 4.7f, 0.006f),
        Cut(R.drawable.cut_x_y_4, 0.665f, 0.864f, 4.2f, 0.03f),
    ),
    'Z' to listOf(
        Cut(R.drawable.cut_x_z_1, 0.681f, 0.932f, 1.8f, -0.018f),
        Cut(R.drawable.cut_x_z_2, 0.614f, 0.852f, 2.2f, 0.032f),
    ),
)
