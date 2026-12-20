// AI-RF Hardware Compiler v1 - synthesizable digital baseband core
// This module produces QPSK complex symbols (I/Q) and an NCO phase accumulator.
// It does NOT generate an RF carrier or transmit through the tablet's radios.
module qpsk_nco #(
    parameter int PHASE_WIDTH = 32,
    parameter logic [PHASE_WIDTH-1:0] PHASE_INCREMENT = 32'd1,
    parameter int AMP = 16'sd16383
) (
    input  logic clk,
    input  logic rst_n,
    input  logic symbol_valid,
    input  logic bit_i,
    input  logic bit_q,
    output logic signed [15:0] i_out,
    output logic signed [15:0] q_out,
    output logic iq_valid,
    output logic [PHASE_WIDTH-1:0] nco_phase
);
    // Continuous digital phase accumulator. PHASE_INCREMENT controls
    // normalized phase advance per clock; it is not an RF frequency setting.
    always_ff @(posedge clk or negedge rst_n) begin
        if (!rst_n)
            nco_phase <= '0;
        else
            nco_phase <= nco_phase + PHASE_INCREMENT;
    end

    // Gray-coded QPSK mapping, normalized baseband symbols:
    // 00 -> (+I,+Q), 01 -> (+I,-Q), 11 -> (-I,-Q), 10 -> (-I,+Q)
    always_ff @(posedge clk or negedge rst_n) begin
        if (!rst_n) begin
            i_out    <= '0;
            q_out    <= '0;
            iq_valid <= 1'b0;
        end else begin
            iq_valid <= symbol_valid;
            if (symbol_valid) begin
                i_out <= bit_i ? -AMP[15:0] : AMP[15:0];
                q_out <= bit_q ? -AMP[15:0] : AMP[15:0];
            end
        end
    end
endmodule
